package io.github.kiwiwhale.kiwi.voice.dave

import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.lang.foreign.MemorySegment

/** How the DAVE protocol talks back to the voice gateway. */
internal interface DaveOutput {
    suspend fun sendJson(op: Int, data: JsonObject)

    suspend fun sendBinary(op: Int, payload: ByteArray)
}

private const val INIT_TRANSITION = 0

/**
 * The client side of Discord's end-to-end encryption for one voice connection, following the
 * reference session manager in libdave. Signaling calls must come one at a time, in order.
 * [encrypt] and [decrypt] may run alongside them.
 */
internal class Dave(
    private val lib: LibDave,
    private val selfId: String,
    private val channelId: Long,
    private val output: DaveOutput,
) : AutoCloseable {
    private val log = Log("kiwi.voice.dave")
    private val lock = Any()
    private val session = lib.createSession()
    private val encryptor = lib.createEncryptor()
    private val decryptors = HashMap<String, MemorySegment>()
    private val users = LinkedHashSet<String>()
    private val transitions = HashMap<Int, Int>()

    /** 0 while the channel isn't end-to-end encrypted. */
    @Volatile
    private var sendingVersion = 0
    private var receivingVersion = 0

    @Volatile
    private var canSend = false
    private var closed = false

    /** Whether a frame given to [encrypt] would go out now. */
    val ready: Boolean get() = sendingVersion == 0 || canSend

    val encrypted: Boolean get() = sendingVersion != 0

    val others: Boolean get() = synchronized(lock) { users.any { it != selfId } }

    fun assignSsrc(ssrc: Int) = synchronized(lock) { if (!closed) lib.assignOpusSsrc(encryptor, ssrc) }

    /** null while there is no key yet: such audio must not be sent in the clear. */
    fun encrypt(ssrc: Int, frame: ByteArray): ByteArray? = synchronized(lock) {
        when {
            closed -> null
            sendingVersion == 0 -> frame
            !canSend -> null
            else -> lib.encrypt(encryptor, ssrc, frame)
        }
    }

    fun decrypt(userId: String, frame: ByteArray): ByteArray? = synchronized(lock) {
        when {
            closed -> null
            receivingVersion == 0 -> frame
            else -> decryptors[userId]?.let { lib.decrypt(it, frame) }
        }
    }

    fun usersConnected(ids: List<String>): Unit = synchronized(lock) {
        if (closed) return
        for (id in ids) {
            users.add(id)
            lib.addUser(session, id)
            updateDecryptor(id, receivingVersion)
        }
    }

    fun userLeft(userId: String): Unit = synchronized(lock) {
        if (closed) return
        users.remove(userId)
        lib.removeUser(session, userId)
        decryptors.remove(userId)?.let(lib::destroyDecryptor)
    }

    /** The voice server named the protocol version in the session description. */
    suspend fun begin(version: Int) {
        if (version > 0) {
            newGroup(version)
            sendKeyPackage()
        } else synchronized(lock) {
            prepare(INIT_TRANSITION, version)
        }
    }

    suspend fun prepareTransition(transitionId: Int, version: Int) {
        synchronized(lock) { prepare(transitionId, version) }
        ready(transitionId)
    }

    fun executeTransition(transitionId: Int): Unit = synchronized(lock) {
        if (closed) return
        val version = transitions.remove(transitionId) ?: return
        if (version == 0) lib.resetSession(session)
        applySending(version)
    }

    suspend fun prepareEpoch(epoch: Int, version: Int) {
        if (epoch != 1) return synchronized(lock) { lib.setSessionVersion(session, version) }
        newGroup(version)
        sendKeyPackage()
    }

    fun externalSender(payload: ByteArray) = synchronized(lock) {
        if (!closed) lib.setExternalSender(session, payload)
    }

    suspend fun proposals(payload: ByteArray) {
        val reply = synchronized(lock) { if (closed) null else lib.processProposals(session, payload) } ?: return
        if (reply.isNotEmpty()) output.sendBinary(28, reply)
    }

    suspend fun commit(transitionId: Int, payload: ByteArray) {
        val result = synchronized(lock) {
            if (closed) return
            lib.processCommit(session, payload).also {
                if (it == LibDave.CommitResult.APPLIED) prepare(transitionId, lib.sessionVersion(session))
            }
        }
        when (result) {
            LibDave.CommitResult.IGNORED -> Unit
            LibDave.CommitResult.APPLIED -> ready(transitionId)
            LibDave.CommitResult.FAILED -> {
                log.warn("Could not apply an encryption update, joining the group again")
                invalid(transitionId)
                begin(synchronized(lock) { lib.sessionVersion(session) })
            }
        }
    }

    suspend fun welcome(transitionId: Int, payload: ByteArray) {
        val joined = synchronized(lock) {
            if (closed) return
            lib.processWelcome(session, payload).also { if (it) prepare(transitionId, lib.sessionVersion(session)) }
        }
        if (joined) ready(transitionId) else {
            log.warn("Could not join the encryption group, asking again")
            invalid(transitionId)
            sendKeyPackage()
        }
    }

    private fun newGroup(version: Int) = synchronized(lock) {
        if (!closed) lib.initSession(session, version, channelId, selfId)
    }

    private suspend fun sendKeyPackage() {
        val keyPackage = synchronized(lock) { if (closed) null else lib.keyPackage(session) } ?: return
        output.sendBinary(26, keyPackage)
    }

    private suspend fun ready(transitionId: Int) {
        if (transitionId != INIT_TRANSITION) {
            output.sendJson(23, buildJsonObject { put("transition_id", transitionId) })
        }
    }

    private suspend fun invalid(transitionId: Int) =
        output.sendJson(31, buildJsonObject { put("transition_id", transitionId) })

    // Receiving switches at once, sending waits for the server to say everyone is ready.
    private fun prepare(transitionId: Int, version: Int) {
        if (closed) return
        receivingVersion = version
        users.forEach { updateDecryptor(it, version) }
        if (transitionId == INIT_TRANSITION) applySending(version) else transitions[transitionId] = version
    }

    private fun applySending(version: Int) {
        if (version == 0) {
            sendingVersion = 0
            canSend = false
        } else {
            canSend = lib.withRatchet(session, selfId) { lib.setEncryptorRatchet(encryptor, it) }
            sendingVersion = version
        }
    }

    private fun updateDecryptor(userId: String, version: Int) {
        if (userId == selfId) return
        val decryptor = decryptors.getOrPut(userId) { lib.createDecryptor() }
        if (version == 0) {
            lib.setDecryptorPassthrough(decryptor, true)
        } else {
            lib.withRatchet(session, userId) {
                lib.setDecryptorPassthrough(decryptor, false)
                lib.setDecryptorRatchet(decryptor, it)
            }
        }
    }

    override fun close(): Unit = synchronized(lock) {
        if (closed) return
        closed = true
        decryptors.values.forEach(lib::destroyDecryptor)
        decryptors.clear()
        lib.destroyEncryptor(encryptor)
        lib.destroySession(session)
    }
}

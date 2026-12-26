package io.github.kiwiwhale.kiwi.voice

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.Log
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_BOOLEAN
import java.lang.foreign.ValueLayout.JAVA_BYTE
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG
import java.lang.foreign.ValueLayout.JAVA_SHORT
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.nio.file.Files
import java.nio.file.Path

private const val AUDIO = 0
private const val OPUS = 1

/**
 * The C API of Discord's libdave (https://github.com/discord/libdave), which does the end-to-end
 * encryption that voice requires. Handles are opaque pointers.
 */
internal class LibDave private constructor(private val symbols: SymbolLookup) {
    private val linker = Linker.nativeLinker()

    private fun function(name: String, descriptor: FunctionDescriptor): MethodHandle = linker.downcallHandle(
        symbols.find(name).orElseThrow { KiwiException("libdave has no $name. Use version 1.3.0 or newer") },
        descriptor,
    )

    private fun void(name: String, vararg arguments: java.lang.foreign.MemoryLayout) =
        function(name, FunctionDescriptor.ofVoid(*arguments))

    private val maxVersion = function("daveMaxSupportedProtocolVersion", FunctionDescriptor.of(JAVA_SHORT))
    private val free = void("daveFree", ADDRESS)
    private val sessionCreate = function("daveSessionCreate", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, ADDRESS, ADDRESS))
    private val sessionDestroy = void("daveSessionDestroy", ADDRESS)
    private val sessionInit = void("daveSessionInit", ADDRESS, JAVA_SHORT, JAVA_LONG, ADDRESS)
    private val sessionReset = void("daveSessionReset", ADDRESS)
    private val sessionSetVersion = void("daveSessionSetProtocolVersion", ADDRESS, JAVA_SHORT)
    private val sessionVersion = function("daveSessionGetProtocolVersion", FunctionDescriptor.of(JAVA_SHORT, ADDRESS))
    private val setExternalSender = void("daveSessionSetExternalSender", ADDRESS, ADDRESS, JAVA_LONG)
    private val addUser = void("daveSessionAddRecognizedUser", ADDRESS, ADDRESS)
    private val removeUser = void("daveSessionRemoveRecognizedUser", ADDRESS, ADDRESS)
    private val processProposals = void("daveSessionProcessProposals", ADDRESS, ADDRESS, JAVA_LONG, ADDRESS, ADDRESS)
    private val processCommit = function("daveSessionProcessCommit", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, JAVA_LONG))
    private val processWelcome = function("daveSessionProcessWelcome", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, JAVA_LONG))
    private val keyPackage = void("daveSessionGetMarshalledKeyPackage", ADDRESS, ADDRESS, ADDRESS)
    private val keyRatchet = function("daveSessionGetKeyRatchet", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS))
    private val ratchetDestroy = void("daveKeyRatchetDestroy", ADDRESS)
    private val commitFailed = function("daveCommitResultIsFailed", FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS))
    private val commitIgnored = function("daveCommitResultIsIgnored", FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS))
    private val commitDestroy = void("daveCommitResultDestroy", ADDRESS)
    private val welcomeDestroy = void("daveWelcomeResultDestroy", ADDRESS)
    private val encryptorCreate = function("daveEncryptorCreate", FunctionDescriptor.of(ADDRESS))
    private val encryptorDestroy = void("daveEncryptorDestroy", ADDRESS)
    private val encryptorSetRatchet = void("daveEncryptorSetKeyRatchet", ADDRESS, ADDRESS)
    private val encryptorPassthrough = void("daveEncryptorSetPassthroughMode", ADDRESS, JAVA_BOOLEAN)
    private val assignSsrc = void("daveEncryptorAssignSsrcToCodec", ADDRESS, JAVA_INT, JAVA_INT)
    private val maxCiphertext = function("daveEncryptorGetMaxCiphertextByteSize", FunctionDescriptor.of(JAVA_LONG, ADDRESS, JAVA_INT, JAVA_LONG))
    private val encrypt = function(
        "daveEncryptorEncrypt",
        FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS, JAVA_LONG, ADDRESS, JAVA_LONG, ADDRESS),
    )
    private val decryptorCreate = function("daveDecryptorCreate", FunctionDescriptor.of(ADDRESS))
    private val decryptorDestroy = void("daveDecryptorDestroy", ADDRESS)
    private val decryptorRatchet = void("daveDecryptorTransitionToKeyRatchet", ADDRESS, ADDRESS)
    private val decryptorPassthrough = void("daveDecryptorTransitionToPassthroughMode", ADDRESS, JAVA_BOOLEAN)
    private val maxPlaintext = function("daveDecryptorGetMaxPlaintextByteSize", FunctionDescriptor.of(JAVA_LONG, ADDRESS, JAVA_INT, JAVA_LONG))
    private val decrypt = function(
        "daveDecryptorDecrypt",
        FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_LONG, ADDRESS, JAVA_LONG, ADDRESS),
    )
    private val setLogSink = void("daveSetLogSinkCallback", ADDRESS)

    private fun MethodHandle.call(vararg arguments: Any): Any? = invokeWithArguments(*arguments)

    private fun Arena.bytes(value: ByteArray): MemorySegment =
        allocate(maxOf(1, value.size).toLong()).also { MemorySegment.copy(value, 0, it, JAVA_BYTE, 0, value.size) }

    /** Reads an array the library allocated through `uint8_t** data, size_t* length`, then frees it. */
    private fun take(fill: (data: MemorySegment, length: MemorySegment) -> Unit): ByteArray = Arena.ofConfined().use { arena ->
        val data = arena.allocate(ADDRESS)
        val length = arena.allocate(JAVA_LONG)
        fill(data, length)
        val pointer = data.get(ADDRESS, 0)
        if (pointer.address() == 0L) return ByteArray(0)
        val bytes = pointer.reinterpret(length.get(JAVA_LONG, 0)).toArray(JAVA_BYTE)
        free.call(pointer)
        bytes
    }

    val protocolVersion: Int get() = (maxVersion.call() as Short).toInt()

    fun createSession(): MemorySegment =
        sessionCreate.call(MemorySegment.NULL, MemorySegment.NULL, MemorySegment.NULL, MemorySegment.NULL) as MemorySegment

    fun destroySession(session: MemorySegment) {
        sessionDestroy.call(session)
    }

    fun init(session: MemorySegment, version: Int, groupId: Long, selfId: String) {
        Arena.ofConfined().use { sessionInit.call(session, version.toShort(), groupId, it.allocateFrom(selfId)) }
    }

    fun reset(session: MemorySegment) {
        sessionReset.call(session)
    }

    fun setVersion(session: MemorySegment, version: Int) {
        sessionSetVersion.call(session, version.toShort())
    }

    fun version(session: MemorySegment): Int = (sessionVersion.call(session) as Short).toInt()

    fun externalSender(session: MemorySegment, value: ByteArray) {
        Arena.ofConfined().use { setExternalSender.call(session, it.bytes(value), value.size.toLong()) }
    }

    fun addUser(session: MemorySegment, userId: String) {
        Arena.ofConfined().use { addUser.call(session, it.allocateFrom(userId)) }
    }

    fun removeUser(session: MemorySegment, userId: String) {
        Arena.ofConfined().use { removeUser.call(session, it.allocateFrom(userId)) }
    }

    /** Returns the commit (and welcome) to send, or nothing. */
    fun proposals(session: MemorySegment, value: ByteArray): ByteArray = Arena.ofConfined().use { arena ->
        take { data, length -> processProposals.call(session, arena.bytes(value), value.size.toLong(), data, length) }
    }

    enum class CommitResult { APPLIED, IGNORED, FAILED }

    fun commit(session: MemorySegment, value: ByteArray): CommitResult = Arena.ofConfined().use { arena ->
        val result = processCommit.call(session, arena.bytes(value), value.size.toLong()) as MemorySegment
        if (result.address() == 0L) return CommitResult.FAILED
        try {
            when {
                commitIgnored.call(result) as Boolean -> CommitResult.IGNORED
                commitFailed.call(result) as Boolean -> CommitResult.FAILED
                else -> CommitResult.APPLIED
            }
        } finally {
            commitDestroy.call(result)
        }
    }

    /** Whether the group in the welcome message was joined. */
    fun welcome(session: MemorySegment, value: ByteArray): Boolean = Arena.ofConfined().use { arena ->
        val result = processWelcome.call(session, arena.bytes(value), value.size.toLong()) as MemorySegment
        if (result.address() == 0L) return false
        welcomeDestroy.call(result)
        true
    }

    fun keyPackage(session: MemorySegment): ByteArray = take { data, length -> keyPackage.call(session, data, length) }

    /** Gives [use] the user's key ratchet, if the group has one, and frees it afterwards. */
    fun withRatchet(session: MemorySegment, userId: String, use: (MemorySegment) -> Unit): Boolean {
        val ratchet = Arena.ofConfined().use { keyRatchet.call(session, it.allocateFrom(userId)) as MemorySegment }
        if (ratchet.address() == 0L) return false
        try {
            use(ratchet)
        } finally {
            ratchetDestroy.call(ratchet)
        }
        return true
    }

    fun createEncryptor(): MemorySegment = encryptorCreate.call() as MemorySegment

    fun destroyEncryptor(encryptor: MemorySegment) {
        encryptorDestroy.call(encryptor)
    }

    fun encryptorRatchet(encryptor: MemorySegment, ratchet: MemorySegment) {
        encryptorSetRatchet.call(encryptor, ratchet)
    }

    fun encryptorPassthrough(encryptor: MemorySegment, enabled: Boolean) {
        encryptorPassthrough.call(encryptor, enabled)
    }

    fun assignOpus(encryptor: MemorySegment, ssrc: Int) {
        assignSsrc.call(encryptor, ssrc, OPUS)
    }

    /** null if the frame could not be encrypted. */
    fun encrypt(encryptor: MemorySegment, ssrc: Int, frame: ByteArray): ByteArray? = Arena.ofConfined().use { arena ->
        val capacity = maxCiphertext.call(encryptor, AUDIO, frame.size.toLong()) as Long
        val out = arena.allocate(maxOf(1, capacity))
        val written = arena.allocate(JAVA_LONG)
        val code = encrypt.call(encryptor, AUDIO, ssrc, arena.bytes(frame), frame.size.toLong(), out, capacity, written) as Int
        if (code != 0) return null
        out.asSlice(0, written.get(JAVA_LONG, 0)).toArray(JAVA_BYTE)
    }

    fun createDecryptor(): MemorySegment = decryptorCreate.call() as MemorySegment

    fun destroyDecryptor(decryptor: MemorySegment) {
        decryptorDestroy.call(decryptor)
    }

    fun decryptorRatchet(decryptor: MemorySegment, ratchet: MemorySegment) {
        decryptorRatchet.call(decryptor, ratchet)
    }

    fun decryptorPassthrough(decryptor: MemorySegment, enabled: Boolean) {
        decryptorPassthrough.call(decryptor, enabled)
    }

    /** null if the frame could not be decrypted. */
    fun decrypt(decryptor: MemorySegment, frame: ByteArray): ByteArray? = Arena.ofConfined().use { arena ->
        val capacity = maxOf(frame.size.toLong(), maxPlaintext.call(decryptor, AUDIO, frame.size.toLong()) as Long)
        val out = arena.allocate(maxOf(1, capacity))
        val written = arena.allocate(JAVA_LONG)
        val code = decrypt.call(decryptor, AUDIO, arena.bytes(frame), frame.size.toLong(), out, capacity, written) as Int
        if (code != 0) return null
        out.asSlice(0, written.get(JAVA_LONG, 0)).toArray(JAVA_BYTE)
    }

    /** libdave prints to standard output unless it is given somewhere else to write. */
    private fun routeLogs() {
        val handler = MethodHandles.lookup().findStatic(
            LibDaveLog::class.java, "write",
            MethodType.methodType(
                Void.TYPE, Integer.TYPE, MemorySegment::class.java, Integer.TYPE, MemorySegment::class.java,
            ),
        )
        val stub = linker.upcallStub(handler, FunctionDescriptor.ofVoid(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS), Arena.global())
        setLogSink.call(stub)
    }

    companion object {
        @Volatile
        private var loaded: LibDave? = null

        /** Loads the library once. [path] points at the file when it isn't in a usual place. */
        fun load(path: String?): LibDave = loaded ?: synchronized(this) {
            loaded ?: LibDave(find(path)).also {
                it.routeLogs()
                loaded = it
            }
        }

        private fun find(path: String?): SymbolLookup {
            val name = System.mapLibraryName("dave")
            val explicit = path ?: System.getenv("KIWI_LIBDAVE")
            if (explicit != null && !Files.isRegularFile(Path.of(explicit))) {
                throw KiwiException("libdave not found at $explicit")
            }
            val candidates = if (explicit != null) listOf(Path.of(explicit)) else {
                listOf("lib", ".", "/opt/homebrew/lib", "/usr/local/lib", "/usr/lib").map { Path.of(it, name) }
            }
            val file = candidates.firstOrNull { Files.isRegularFile(it) }
            return try {
                if (file != null) SymbolLookup.libraryLookup(file.toAbsolutePath(), Arena.global())
                else SymbolLookup.libraryLookup(name, Arena.global())
            } catch (e: IllegalArgumentException) {
                throw KiwiException(
                    "Voice needs libdave. Put $name in ./lib, or set kiwi.voice.libdave. " +
                        "Download it from https://github.com/discord/libdave/releases", e,
                )
            }
        }
    }
}

/** Receives libdave's log lines. Called from native code, so it must never throw. */
internal object LibDaveLog {
    private val log = Log("kiwi.voice.dave")

    @JvmStatic
    fun write(severity: Int, file: MemorySegment, line: Int, message: MemorySegment) {
        try {
            if (severity != 3) return
            log.warn(message.reinterpret(4096).getString(0))
        } catch (_: Throwable) {
        }
    }
}

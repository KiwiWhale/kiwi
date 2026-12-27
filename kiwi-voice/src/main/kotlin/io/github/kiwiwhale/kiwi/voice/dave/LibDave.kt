package io.github.kiwiwhale.kiwi.voice.dave

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.log.Log
import java.lang.foreign.*
import java.lang.foreign.ValueLayout.*
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.nio.file.Files
import java.nio.file.Path

// Values from libdave's enums.
private const val MEDIA_AUDIO = 0
private const val CODEC_OPUS = 1
private const val LOG_ERROR = 3
private const val SUCCESS = 0

/**
 * Kotlin calls into Discord's libdave (https://github.com/discord/libdave), the C library for the
 * end-to-end encryption that voice requires. It only translates: [Dave] decides what to call and when.
 *
 * A call has one session, which agrees on keys, one encryptor for what the bot sends, and a decryptor
 * for each user it hears. A key ratchet carries a user's keys from the session to the other two.
 * Sessions, encryptors and decryptors are pointers, and each one created must be destroyed.
 */
internal class LibDave private constructor(private val symbols: SymbolLookup) {
    private val linker = Linker.nativeLinker()

    private fun function(name: String, descriptor: FunctionDescriptor): MethodHandle = linker.downcallHandle(
        symbols.find(name).orElseThrow { KiwiException("libdave has no $name. Use version 1.3.0 or newer") },
        descriptor,
    )

    private fun void(name: String, vararg arguments: MemoryLayout) =
        function(name, FunctionDescriptor.ofVoid(*arguments))

    private val daveMaxSupportedProtocolVersion = function("daveMaxSupportedProtocolVersion", FunctionDescriptor.of(JAVA_SHORT))
    private val daveFree = void("daveFree", ADDRESS)

    // Session
    private val daveSessionCreate = function("daveSessionCreate", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, ADDRESS, ADDRESS))
    private val daveSessionDestroy = void("daveSessionDestroy", ADDRESS)
    private val daveSessionInit = void("daveSessionInit", ADDRESS, JAVA_SHORT, JAVA_LONG, ADDRESS)
    private val daveSessionReset = void("daveSessionReset", ADDRESS)
    private val daveSessionSetProtocolVersion = void("daveSessionSetProtocolVersion", ADDRESS, JAVA_SHORT)
    private val daveSessionGetProtocolVersion = function("daveSessionGetProtocolVersion", FunctionDescriptor.of(JAVA_SHORT, ADDRESS))
    private val daveSessionSetExternalSender = void("daveSessionSetExternalSender", ADDRESS, ADDRESS, JAVA_LONG)
    private val daveSessionAddRecognizedUser = void("daveSessionAddRecognizedUser", ADDRESS, ADDRESS)
    private val daveSessionRemoveRecognizedUser = void("daveSessionRemoveRecognizedUser", ADDRESS, ADDRESS)
    private val daveSessionProcessProposals = void("daveSessionProcessProposals", ADDRESS, ADDRESS, JAVA_LONG, ADDRESS, ADDRESS)
    private val daveSessionProcessCommit = function("daveSessionProcessCommit", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, JAVA_LONG))
    private val daveSessionProcessWelcome = function("daveSessionProcessWelcome", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, JAVA_LONG))
    private val daveSessionGetMarshalledKeyPackage = void("daveSessionGetMarshalledKeyPackage", ADDRESS, ADDRESS, ADDRESS)
    private val daveSessionGetKeyRatchet = function("daveSessionGetKeyRatchet", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS))
    private val daveKeyRatchetDestroy = void("daveKeyRatchetDestroy", ADDRESS)

    // Results of a commit or welcome
    private val daveCommitResultIsFailed = function("daveCommitResultIsFailed", FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS))
    private val daveCommitResultIsIgnored = function("daveCommitResultIsIgnored", FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS))
    private val daveCommitResultDestroy = void("daveCommitResultDestroy", ADDRESS)
    private val daveWelcomeResultDestroy = void("daveWelcomeResultDestroy", ADDRESS)

    // Encryptor
    private val daveEncryptorCreate = function("daveEncryptorCreate", FunctionDescriptor.of(ADDRESS))
    private val daveEncryptorDestroy = void("daveEncryptorDestroy", ADDRESS)
    private val daveEncryptorSetKeyRatchet = void("daveEncryptorSetKeyRatchet", ADDRESS, ADDRESS)
    private val daveEncryptorSetPassthroughMode = void("daveEncryptorSetPassthroughMode", ADDRESS, JAVA_BOOLEAN)
    private val daveEncryptorAssignSsrcToCodec = void("daveEncryptorAssignSsrcToCodec", ADDRESS, JAVA_INT, JAVA_INT)
    private val daveEncryptorGetMaxCiphertextByteSize = function("daveEncryptorGetMaxCiphertextByteSize", FunctionDescriptor.of(JAVA_LONG, ADDRESS, JAVA_INT, JAVA_LONG))
    private val daveEncryptorEncrypt = function(
        "daveEncryptorEncrypt",
        FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS, JAVA_LONG, ADDRESS, JAVA_LONG, ADDRESS),
    )

    // Decryptor
    private val daveDecryptorCreate = function("daveDecryptorCreate", FunctionDescriptor.of(ADDRESS))
    private val daveDecryptorDestroy = void("daveDecryptorDestroy", ADDRESS)
    private val daveDecryptorTransitionToKeyRatchet = void("daveDecryptorTransitionToKeyRatchet", ADDRESS, ADDRESS)
    private val daveDecryptorTransitionToPassthroughMode = void("daveDecryptorTransitionToPassthroughMode", ADDRESS, JAVA_BOOLEAN)
    private val daveDecryptorGetMaxPlaintextByteSize = function("daveDecryptorGetMaxPlaintextByteSize", FunctionDescriptor.of(JAVA_LONG, ADDRESS, JAVA_INT, JAVA_LONG))
    private val daveDecryptorDecrypt = function(
        "daveDecryptorDecrypt",
        FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_LONG, ADDRESS, JAVA_LONG, ADDRESS),
    )

    // Library
    private val daveSetLogSinkCallback = void("daveSetLogSinkCallback", ADDRESS)

    private fun MethodHandle.call(vararg arguments: Any): Any? = invokeWithArguments(*arguments)

    private fun Arena.bytes(value: ByteArray): MemorySegment =
        allocate(maxOf(1, value.size).toLong()).also { MemorySegment.copy(value, 0, it, JAVA_BYTE, 0, value.size) }

    /** Reads an array the library allocated through `uint8_t** data, size_t* length`, then frees it. */
    private fun readArray(fill: (data: MemorySegment, length: MemorySegment) -> Unit): ByteArray = Arena.ofConfined().use { arena ->
        val data = arena.allocate(ADDRESS)
        val length = arena.allocate(JAVA_LONG)
        fill(data, length)
        val pointer = data.get(ADDRESS, 0)
        if (pointer.address() == 0L) return ByteArray(0)
        val bytes = pointer.reinterpret(length.get(JAVA_LONG, 0)).toArray(JAVA_BYTE)
        daveFree.call(pointer)
        bytes
    }

    val protocolVersion: Int get() = (daveMaxSupportedProtocolVersion.call() as Short).toInt()

    fun createSession(): MemorySegment =
        daveSessionCreate.call(MemorySegment.NULL, MemorySegment.NULL, MemorySegment.NULL, MemorySegment.NULL) as MemorySegment

    fun destroySession(session: MemorySegment) {
        daveSessionDestroy.call(session)
    }

    fun initSession(session: MemorySegment, version: Int, groupId: Long, selfId: String) {
        Arena.ofConfined().use { daveSessionInit.call(session, version.toShort(), groupId, it.allocateFrom(selfId)) }
    }

    fun resetSession(session: MemorySegment) {
        daveSessionReset.call(session)
    }

    fun setSessionVersion(session: MemorySegment, version: Int) {
        daveSessionSetProtocolVersion.call(session, version.toShort())
    }

    fun sessionVersion(session: MemorySegment): Int = (daveSessionGetProtocolVersion.call(session) as Short).toInt()

    fun setExternalSender(session: MemorySegment, value: ByteArray) {
        Arena.ofConfined().use { daveSessionSetExternalSender.call(session, it.bytes(value), value.size.toLong()) }
    }

    fun addUser(session: MemorySegment, userId: String) {
        Arena.ofConfined().use { daveSessionAddRecognizedUser.call(session, it.allocateFrom(userId)) }
    }

    fun removeUser(session: MemorySegment, userId: String) {
        Arena.ofConfined().use { daveSessionRemoveRecognizedUser.call(session, it.allocateFrom(userId)) }
    }

    /** Returns the commit (and welcome) to send, or nothing. */
    fun processProposals(session: MemorySegment, value: ByteArray): ByteArray = Arena.ofConfined().use { arena ->
        readArray { data, length -> daveSessionProcessProposals.call(session, arena.bytes(value), value.size.toLong(), data, length) }
    }

    enum class CommitResult { APPLIED, IGNORED, FAILED }

    fun processCommit(session: MemorySegment, value: ByteArray): CommitResult = Arena.ofConfined().use { arena ->
        val result = daveSessionProcessCommit.call(session, arena.bytes(value), value.size.toLong()) as MemorySegment
        if (result.address() == 0L) return CommitResult.FAILED
        try {
            when {
                daveCommitResultIsIgnored.call(result) as Boolean -> CommitResult.IGNORED
                daveCommitResultIsFailed.call(result) as Boolean -> CommitResult.FAILED
                else -> CommitResult.APPLIED
            }
        } finally {
            daveCommitResultDestroy.call(result)
        }
    }

    /** Whether the group in the welcome message was joined. */
    fun processWelcome(session: MemorySegment, value: ByteArray): Boolean = Arena.ofConfined().use { arena ->
        val result = daveSessionProcessWelcome.call(session, arena.bytes(value), value.size.toLong()) as MemorySegment
        if (result.address() == 0L) return false
        daveWelcomeResultDestroy.call(result)
        true
    }

    fun keyPackage(session: MemorySegment): ByteArray = readArray { data, length -> daveSessionGetMarshalledKeyPackage.call(session, data, length) }

    /** Gives [block] the user's key ratchet, if the group has one, and frees it afterwards. */
    fun withRatchet(session: MemorySegment, userId: String, block: (MemorySegment) -> Unit): Boolean {
        val ratchet = Arena.ofConfined().use { daveSessionGetKeyRatchet.call(session, it.allocateFrom(userId)) as MemorySegment }
        if (ratchet.address() == 0L) return false
        try {
            block(ratchet)
        } finally {
            daveKeyRatchetDestroy.call(ratchet)
        }
        return true
    }

    fun createEncryptor(): MemorySegment = daveEncryptorCreate.call() as MemorySegment

    fun destroyEncryptor(encryptor: MemorySegment) {
        daveEncryptorDestroy.call(encryptor)
    }

    fun setEncryptorRatchet(encryptor: MemorySegment, ratchet: MemorySegment) {
        daveEncryptorSetKeyRatchet.call(encryptor, ratchet)
    }

    fun setEncryptorPassthrough(encryptor: MemorySegment, enabled: Boolean) {
        daveEncryptorSetPassthroughMode.call(encryptor, enabled)
    }

    fun assignOpusSsrc(encryptor: MemorySegment, ssrc: Int) {
        daveEncryptorAssignSsrcToCodec.call(encryptor, ssrc, CODEC_OPUS)
    }

    /** null if the frame could not be encrypted. */
    fun encrypt(encryptor: MemorySegment, ssrc: Int, frame: ByteArray): ByteArray? = Arena.ofConfined().use { arena ->
        val capacity = daveEncryptorGetMaxCiphertextByteSize.call(encryptor, MEDIA_AUDIO, frame.size.toLong()) as Long
        val out = arena.allocate(maxOf(1, capacity))
        val written = arena.allocate(JAVA_LONG)
        val code = daveEncryptorEncrypt.call(encryptor, MEDIA_AUDIO, ssrc, arena.bytes(frame), frame.size.toLong(), out, capacity, written) as Int
        if (code != SUCCESS) return null
        out.asSlice(0, written.get(JAVA_LONG, 0)).toArray(JAVA_BYTE)
    }

    fun createDecryptor(): MemorySegment = daveDecryptorCreate.call() as MemorySegment

    fun destroyDecryptor(decryptor: MemorySegment) {
        daveDecryptorDestroy.call(decryptor)
    }

    fun setDecryptorRatchet(decryptor: MemorySegment, ratchet: MemorySegment) {
        daveDecryptorTransitionToKeyRatchet.call(decryptor, ratchet)
    }

    fun setDecryptorPassthrough(decryptor: MemorySegment, enabled: Boolean) {
        daveDecryptorTransitionToPassthroughMode.call(decryptor, enabled)
    }

    /** null if the frame could not be decrypted. */
    fun decrypt(decryptor: MemorySegment, frame: ByteArray): ByteArray? = Arena.ofConfined().use { arena ->
        val capacity = maxOf(frame.size.toLong(), daveDecryptorGetMaxPlaintextByteSize.call(decryptor, MEDIA_AUDIO, frame.size.toLong()) as Long)
        val out = arena.allocate(maxOf(1, capacity))
        val written = arena.allocate(JAVA_LONG)
        val code = daveDecryptorDecrypt.call(decryptor, MEDIA_AUDIO, arena.bytes(frame), frame.size.toLong(), out, capacity, written) as Int
        if (code != SUCCESS) return null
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
        daveSetLogSinkCallback.call(stub)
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
            if (severity != LOG_ERROR) return
            log.warn(message.reinterpret(4096).getString(0))
        } catch (_: Throwable) {
        }
    }
}

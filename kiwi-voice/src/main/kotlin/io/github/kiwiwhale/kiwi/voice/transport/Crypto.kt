package io.github.kiwiwhale.kiwi.voice.transport

import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

internal const val AES_MODE = "aead_aes256_gcm_rtpsize"

internal const val XCHACHA_MODE = "aead_xchacha20_poly1305_rtpsize"

/** An RTP packet as received, still to be decrypted. */
internal class RtpPacket(val sequence: Int, val timestamp: Int, val ssrc: Int, val payload: ByteArray)

/**
 * The encryption between this client and the voice server. A packet is the RTP header, the
 * encrypted payload with its tag, and a 4 byte counter that starts the nonce.
 */
internal class VoiceCrypto(private val mode: String, private val key: ByteArray) {
    private var counter = 0
    private val sealer = cipher()
    private val opener = cipher()

    init {
        require(mode == AES_MODE || mode == XCHACHA_MODE) { "Unsupported mode $mode" }
    }

    private fun cipher(): Cipher =
        Cipher.getInstance(if (mode == AES_MODE) "AES/GCM/NoPadding" else "ChaCha20-Poly1305")

    private fun Cipher.prepare(operation: Int, nonce: ByteArray) {
        if (mode == AES_MODE) {
            init(operation, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce.copyOf(12)))
        } else {
            val full = nonce.copyOf(24)
            val subkey = hchacha20(key, full.copyOf(16))
            val inner = ByteArray(12).also { full.copyInto(it, 4, 16, 24) }
            init(operation, SecretKeySpec(subkey, "ChaCha20"), IvParameterSpec(inner))
        }
    }

    @Synchronized
    fun seal(sequence: Int, timestamp: Int, ssrc: Int, payload: ByteArray): ByteArray {
        val header = ByteBuffer.allocate(12)
            .put(0x80.toByte()).put(0x78).putShort(sequence.toShort()).putInt(timestamp).putInt(ssrc).array()
        val nonce = ByteBuffer.allocate(4).putInt(counter++).array()
        sealer.prepare(Cipher.ENCRYPT_MODE, nonce)
        sealer.updateAAD(header)
        return header + sealer.doFinal(payload) + nonce
    }

    /** null for anything that isn't an audio packet this key can open. */
    @Synchronized
    fun open(packet: ByteArray, length: Int): RtpPacket? {
        if (length < 12 + 4 || packet[0].toInt() and 0xC0 != 0x80 || packet[1].toInt() and 0x7F != 0x78) return null
        val first = packet[0].toInt()
        val extended = first and 0x10 != 0
        val header = 12 + (first and 0x0F) * 4 + if (extended) 4 else 0
        if (length < header + 16 + 4) return null
        val nonce = packet.copyOfRange(length - 4, length)
        var plain = try {
            opener.prepare(Cipher.DECRYPT_MODE, nonce)
            opener.updateAAD(packet, 0, header)
            opener.doFinal(packet, header, length - header - 4)
        } catch (_: java.security.GeneralSecurityException) {
            return null
        }
        if (extended) {
            // The extension's body is encrypted along with the audio and isn't part of it.
            val words = ByteBuffer.wrap(packet, header - 2, 2).short.toInt() and 0xFFFF
            if (plain.size < words * 4) return null
            plain = plain.copyOfRange(words * 4, plain.size)
        }
        if (first and 0x20 != 0 && plain.isNotEmpty()) {
            val padding = plain.last().toInt() and 0xFF
            if (padding > plain.size) return null
            plain = plain.copyOf(plain.size - padding)
        }
        val fields = ByteBuffer.wrap(packet, 2, 10)
        return RtpPacket(fields.short.toInt() and 0xFFFF, fields.int, fields.int, plain)
    }
}

/** The key derivation step of XChaCha20, which the JDK doesn't offer. */
internal fun hchacha20(key: ByteArray, nonce: ByteArray): ByteArray {
    fun word(bytes: ByteArray, at: Int) = (bytes[at].toInt() and 0xFF) or
        ((bytes[at + 1].toInt() and 0xFF) shl 8) or
        ((bytes[at + 2].toInt() and 0xFF) shl 16) or
        ((bytes[at + 3].toInt() and 0xFF) shl 24)

    val state = IntArray(16)
    intArrayOf(0x61707865, 0x3320646e, 0x79622d32, 0x6b206574).copyInto(state)
    for (i in 0 until 8) state[4 + i] = word(key, i * 4)
    for (i in 0 until 4) state[12 + i] = word(nonce, i * 4)

    fun quarter(a: Int, b: Int, c: Int, d: Int) {
        state[a] += state[b]; state[d] = (state[d] xor state[a]).rotateLeft(16)
        state[c] += state[d]; state[b] = (state[b] xor state[c]).rotateLeft(12)
        state[a] += state[b]; state[d] = (state[d] xor state[a]).rotateLeft(8)
        state[c] += state[d]; state[b] = (state[b] xor state[c]).rotateLeft(7)
    }
    repeat(10) {
        quarter(0, 4, 8, 12); quarter(1, 5, 9, 13); quarter(2, 6, 10, 14); quarter(3, 7, 11, 15)
        quarter(0, 5, 10, 15); quarter(1, 6, 11, 12); quarter(2, 7, 8, 13); quarter(3, 4, 9, 14)
    }
    val out = ByteArray(32)
    val words = intArrayOf(state[0], state[1], state[2], state[3], state[12], state[13], state[14], state[15])
    words.forEachIndexed { i, value ->
        for (j in 0 until 4) out[i * 4 + j] = (value ushr (j * 8)).toByte()
    }
    return out
}

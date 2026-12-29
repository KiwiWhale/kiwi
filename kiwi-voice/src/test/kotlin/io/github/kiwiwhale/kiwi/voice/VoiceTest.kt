package io.github.kiwiwhale.kiwi.voice

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.voice.audio.OggOpusReader
import io.github.kiwiwhale.kiwi.voice.audio.OggOpusWriter
import io.github.kiwiwhale.kiwi.voice.audio.SILENCE
import io.github.kiwiwhale.kiwi.voice.audio.opusSamples
import io.github.kiwiwhale.kiwi.voice.transport.AES_MODE
import io.github.kiwiwhale.kiwi.voice.transport.VoiceCrypto
import io.github.kiwiwhale.kiwi.voice.transport.XCHACHA_MODE
import io.github.kiwiwhale.kiwi.voice.transport.hchacha20
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class VoiceTest {
    private fun hex(value: String) = value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun `hchacha20 matches the published vector`() {
        val key = hex("000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f")
        val nonce = hex("000000090000004a0000000031415927")
        val expected = hex("82413b4227b27bfed30e42508a877d73a0f9e4d58a74a853c12ec41326d3ecdc")
        assertTrue(hchacha20(key, nonce).contentEquals(expected))
    }

    @Test
    fun `packets open with the key that sealed them`() {
        val key = ByteArray(32) { it.toByte() }
        for (mode in listOf(AES_MODE, XCHACHA_MODE)) {
            val payload = byteArrayOf(1, 2, 3, 4, 5)
            val packet = VoiceCrypto(mode, key).seal(65535, -5, 42, payload)
            val opened = VoiceCrypto(mode, key).open(packet, packet.size)!!
            assertEquals(65535, opened.sequence)
            assertEquals(-5, opened.timestamp)
            assertEquals(42, opened.ssrc)
            assertTrue(opened.payload.contentEquals(payload))

            packet[13] = (packet[13] + 1).toByte()
            assertEquals(null, VoiceCrypto(mode, key).open(packet, packet.size))
        }
    }

    @Test
    fun `opus packet lengths are read from the first byte`() {
        assertEquals(960, opusSamples(SILENCE))
        assertEquals(1920, opusSamples(byteArrayOf(0xF9.toByte(), 0, 0)))
        assertEquals(480, opusSamples(byteArrayOf(0x00)))
        assertEquals(2880, opusSamples(byteArrayOf(0x18)))
    }

    @Test
    fun `an ogg file written can be read back`() {
        val packets = listOf(SILENCE, ByteArray(255) { 0x78 }, ByteArray(1000) { 0x78 })
        val out = ByteArrayOutputStream()
        OggOpusWriter(out).use { writer -> packets.forEach(writer::write) }

        val reader = OggOpusReader(ByteArrayInputStream(out.toByteArray()))
        for (expected in packets) assertTrue(reader.next()!!.contentEquals(expected))
        assertEquals(null, reader.next())
    }
}

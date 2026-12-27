package io.github.kiwiwhale.kiwi.voice.audio

import io.github.kiwiwhale.kiwi.KiwiException
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 20 ms of silence as an Opus packet. */
internal val SILENCE = byteArrayOf(0xF8.toByte(), 0xFF.toByte(), 0xFE.toByte())

/** How many samples at 48 kHz an Opus packet holds, read from its first bytes (RFC 6716). */
internal fun opusSamples(packet: ByteArray): Int {
    if (packet.isEmpty()) return 0
    val toc = packet[0].toInt() and 0xFF
    val config = toc shr 3
    val frame = when {
        config < 12 -> intArrayOf(480, 960, 1920, 2880)[config % 4]
        config < 16 -> intArrayOf(480, 960)[config % 2]
        else -> intArrayOf(120, 240, 480, 960)[config % 4]
    }
    val frames = when (toc and 3) {
        0 -> 1
        3 -> if (packet.size > 1) packet[1].toInt() and 0x3F else 0
        else -> 2
    }
    return frame * frames
}

/** Reads the Opus packets out of an Ogg file, without decoding them. */
internal class OggOpusReader(private val input: InputStream) {
    private val ready = ArrayDeque<ByteArray>()
    private val partial = ByteArrayOutputStream()
    private var stream: Int? = null
    private var headers = 0

    fun next(): ByteArray? {
        while (ready.isEmpty()) {
            if (!readPage()) return null
        }
        return ready.removeFirst()
    }

    private fun readPage(): Boolean {
        val header = input.readNBytes(27)
        if (header.size < 27) return false
        if (String(header, 0, 4, Charsets.US_ASCII) != "OggS") throw KiwiException("Not an Ogg file")
        val serial = ByteBuffer.wrap(header, 14, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val table = input.readNBytes(header[26].toInt() and 0xFF)
        if (stream == null) stream = serial
        val continued = header[5].toInt() and 1 != 0
        if (!continued) partial.reset()
        var complete: Boolean
        for (entry in table) {
            val size = entry.toInt() and 0xFF
            val segment = input.readNBytes(size)
            if (segment.size < size) return false
            if (serial != stream) continue
            partial.write(segment)
            complete = size < 255
            if (complete) {
                accept(partial.toByteArray())
                partial.reset()
            }
        }
        return true
    }

    private fun accept(packet: ByteArray) {
        if (headers < 2) {
            val magic = if (headers == 0) "OpusHead" else "OpusTags"
            if (packet.size < 8 || String(packet, 0, 8, Charsets.US_ASCII) != magic) {
                throw KiwiException("Not an Ogg Opus file")
            }
            headers++
        } else if (packet.isNotEmpty()) {
            ready.addLast(packet)
        }
    }
}

/** Writes Opus packets into an Ogg file that ordinary players open. */
internal class OggOpusWriter(private val output: OutputStream, private val serial: Int = 0x6b697769) : AutoCloseable {
    private var page = 0
    private var samples = 0L
    private var closed = false

    init {
        val head = ByteBuffer.allocate(19).order(ByteOrder.LITTLE_ENDIAN)
            .put("OpusHead".toByteArray()).put(1).put(2).putShort(0).putInt(48_000).putShort(0).put(0).array()
        val vendor = "kiwi".toByteArray()
        val tags = ByteBuffer.allocate(16 + vendor.size).order(ByteOrder.LITTLE_ENDIAN)
            .put("OpusTags".toByteArray()).putInt(vendor.size).put(vendor).putInt(0).array()
        write(head, flags = 2, granule = 0)
        write(tags, flags = 0, granule = 0)
    }

    fun write(packet: ByteArray) {
        samples += opusSamples(packet)
        write(packet, flags = 0, granule = samples)
    }

    private fun write(packet: ByteArray, flags: Int, granule: Long) {
        val segments = packet.size / 255 + 1
        require(segments <= 255) { "Packet too large" }
        val buffer = ByteBuffer.allocate(27 + segments + packet.size).order(ByteOrder.LITTLE_ENDIAN)
            .put("OggS".toByteArray()).put(0).put(flags.toByte()).putLong(granule)
            .putInt(serial).putInt(page++).putInt(0).put(segments.toByte())
        repeat(segments - 1) { buffer.put(255.toByte()) }
        buffer.put((packet.size % 255).toByte()).put(packet)
        buffer.putInt(22, checksum(buffer.array()))
        output.write(buffer.array())
    }

    override fun close() {
        if (closed) return
        closed = true
        // An empty last page marks the end of the stream.
        val buffer = ByteBuffer.allocate(27).order(ByteOrder.LITTLE_ENDIAN)
            .put("OggS".toByteArray()).put(0).put(4).putLong(samples).putInt(serial).putInt(page++).putInt(0).put(0)
        buffer.putInt(22, checksum(buffer.array()))
        output.write(buffer.array())
        output.close()
    }

    private fun checksum(bytes: ByteArray): Int {
        var crc = 0
        for (byte in bytes) crc = (crc shl 8) xor TABLE[((crc ushr 24) xor byte.toInt()) and 0xFF]
        return crc
    }

    private companion object {
        val TABLE = IntArray(256) { index ->
            var value = index shl 24
            repeat(8) { value = if (value < 0) (value shl 1) xor 0x04C11DB7 else value shl 1 }
            value
        }
    }
}

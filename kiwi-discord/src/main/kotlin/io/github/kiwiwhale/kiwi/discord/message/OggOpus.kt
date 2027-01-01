package io.github.kiwiwhale.kiwi.discord.message

import io.github.kiwiwhale.kiwi.KiwiException
import kotlin.math.ceil

/** What a voice message needs to know about its audio, read without decoding it. */
internal class OggOpus(val seconds: Double, private val packets: IntArray) {
    // Opus spends more bytes on louder, busier sound, which is close enough to draw.
    fun waveform(): ByteArray {
        val points = ceil(seconds * 10).toInt().coerceIn(1, minOf(256, packets.size))
        val sizes = DoubleArray(points) { point ->
            val from = point * packets.size / points
            val to = maxOf(from + 1, (point + 1) * packets.size / points)
            (from until to).sumOf { packets[it] }.toDouble() / (to - from)
        }
        val loudest = sizes.max()
        return ByteArray(points) { (sizes[it] / loudest * 255).toInt().toByte() }
    }

    companion object {
        fun read(bytes: ByteArray): OggOpus {
            fun byte(at: Int) = bytes[at].toInt() and 0xFF
            val packets = ArrayList<Int>()
            var at = 0
            var granule = 0L
            var preSkip = 0
            var length = 0
            var finished = 0
            while (at + 27 <= bytes.size && String(bytes, at, 4, Charsets.US_ASCII) == "OggS") {
                val segments = byte(at + 26)
                var data = at + 27 + segments
                if (data > bytes.size) break
                val size = (0 until segments).sumOf { byte(at + 27 + it) }
                if (data + size > bytes.size) break
                if (finished == 0 && length == 0 && size >= 12 && String(bytes, data, 8, Charsets.US_ASCII) == "OpusHead") {
                    preSkip = byte(data + 10) or (byte(data + 11) shl 8)
                }
                val position = (0..7).fold(0L) { all, i -> all or (byte(at + 6 + i).toLong() shl (8 * i)) }
                if (position > 0) granule = position
                for (i in 0 until segments) {
                    val lacing = byte(at + 27 + i)
                    length += lacing
                    data += lacing
                    if (lacing < 255) {
                        // The first two packets are the headers.
                        if (finished++ >= 2 && length > 0) packets += length
                        length = 0
                    }
                }
                at = data
            }
            val seconds = (granule - preSkip) / 48_000.0
            if (packets.isEmpty() || seconds <= 0) throw KiwiException("A voice message needs Ogg Opus audio")
            return OggOpus(seconds, packets.toIntArray())
        }
    }
}

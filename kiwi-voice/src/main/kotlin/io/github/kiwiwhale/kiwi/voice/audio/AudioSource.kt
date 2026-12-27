package io.github.kiwiwhale.kiwi.voice.audio

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.util.*
import kotlin.time.Duration

/**
 * Audio to play, as Opus packets. Ogg Opus is sent as it is. Everything else goes through ffmpeg,
 * which has to be installed.
 */
interface AudioSource : AutoCloseable {
    /** The next packet, or null at the end. */
    suspend fun next(): ByteArray?

    override fun close() {}

    companion object {
        /** A file on this machine. Never build [path] from what a user typed without checking it. */
        fun file(path: Path): AudioSource {
            if (!Files.isRegularFile(path)) throw KiwiException("No audio file at $path")
            return if (isOggOpus(path)) ogg(Files.newInputStream(path))
            else FfmpegSource(listOf("-protocol_whitelist", "file,pipe", "-i", "file:${path.toAbsolutePath()}"))
        }

        /** [file], starting at [start] and louder or quieter. 1.0 is unchanged. Needs ffmpeg for either. */
        fun file(path: Path, start: Duration, volume: Double): AudioSource {
            if (start == Duration.ZERO && volume == 1.0) return file(path)
            if (!Files.isRegularFile(path)) throw KiwiException("No audio file at $path")
            return FfmpegSource(
                buildList {
                    addAll(listOf("-protocol_whitelist", "file,pipe"))
                    addAll(this@Companion.seek(start))
                    addAll(listOf("-i", "file:${path.toAbsolutePath()}"))
                },
                volume,
            )
        }

        /** An Ogg Opus stream. It is closed with the source. */
        fun ogg(input: InputStream): AudioSource = object : AudioSource {
            private val stream = BufferedInputStream(input)
            private val reader = OggOpusReader(stream)

            override suspend fun next(): ByteArray? = runInterruptible(Dispatchers.IO) { reader.next() }

            override fun close() = stream.close()
        }

        /**
         * A stream on the web, read by ffmpeg. The bot's machine makes the request, so don't pass on
         * any address a user gives unless the bot may reach everything that machine can.
         */
        fun url(address: String): AudioSource = url(address, Duration.ZERO, 1.0)

        /** [url], starting at [start] and louder or quieter. */
        fun url(address: String, start: Duration, volume: Double): AudioSource {
            val scheme = runCatching { URI(address).scheme?.lowercase(Locale.ROOT) }.getOrNull()
            if (scheme != "http" && scheme != "https") throw KiwiException("Only http and https addresses can be played")
            return FfmpegSource(
                buildList {
                    addAll(listOf("-protocol_whitelist", "http,https,tcp,tls,crypto"))
                    addAll(this@Companion.seek(start))
                    addAll(listOf("-i", address))
                },
                volume,
            )
        }

        /** A plain tone, handy to check that voice works. Needs ffmpeg. */
        fun tone(hertz: Int = 440, length: Duration): AudioSource = FfmpegSource(
            listOf("-f", "lavfi", "-i", "sine=frequency=$hertz:sample_rate=48000:duration=${length.inWholeMilliseconds / 1000.0}"),
        )

        // Before -i, so ffmpeg jumps there without decoding what it skips.
        private fun seek(start: Duration): List<String> =
            if (start <= Duration.ZERO) emptyList() else listOf("-ss", (start.inWholeMilliseconds / 1000.0).toString())

        private fun isOggOpus(path: Path): Boolean = Files.newInputStream(path).use { input ->
            val head = input.readNBytes(64)
            head.size >= 36 && String(head, Charsets.ISO_8859_1).let { it.startsWith("OggS") && "OpusHead" in it }
        }
    }
}

private class FfmpegSource(input: List<String>, volume: Double = 1.0) : AudioSource {
    private val process: Process = try {
        ProcessBuilder(
            buildList {
                addAll(listOf("ffmpeg", "-hide_banner", "-loglevel", "error", "-nostdin"))
                addAll(input)
                addAll(if (volume == 1.0) emptyList() else listOf("-af", "volume=$volume"))
                addAll(
                    listOf("-vn", "-map_metadata", "-1", "-ac", "2", "-ar", "48000", "-c:a", "libopus", "-b:a", "96k",
                        "-frame_duration", "20", "-f", "ogg", "pipe:1")
                )
            },
        ).redirectError(ProcessBuilder.Redirect.PIPE).start()
    } catch (e: IOException) {
        throw KiwiException("Playing this needs ffmpeg on the PATH (brew install ffmpeg)", e)
    }

    private val errors = StringBuilder()

    // ffmpeg blocks if nobody reads what it complains about.
    private val drain = Thread.ofVirtual().start {
        val _ = runCatching {
            process.errorStream.bufferedReader().forEachLine { if (errors.length < 2000) errors.appendLine(it) }
        }
    }
    private val stream = BufferedInputStream(process.inputStream)
    private val reader = OggOpusReader(stream)
    private var played = false

    override suspend fun next(): ByteArray? = runInterruptible(Dispatchers.IO) {
        val packet = reader.next()
        if (packet != null) played = true
        else if (!played && process.waitFor() != 0) {
            drain.join(1000)
            throw KiwiException("ffmpeg could not read the audio: ${errors.toString().trim()}")
        }
        packet
    }

    override fun close() {
        process.destroyForcibly()
        stream.close()
    }
}

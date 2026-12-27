package example.command

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.reply
import io.github.kiwiwhale.kiwi.discord.annotation.Autocomplete
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Ephemeral
import io.github.kiwiwhale.kiwi.discord.annotation.GuildOnly
import io.github.kiwiwhale.kiwi.discord.annotation.Option
import io.github.kiwiwhale.kiwi.discord.annotation.Range
import io.github.kiwiwhale.kiwi.discord.bot.Workers
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.voice.Voice
import io.github.kiwiwhale.kiwi.voice.audio.AudioSource
import io.github.kiwiwhale.kiwi.voice.connection.VoiceConnection
import kotlinx.coroutines.delay
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.deleteIfExists
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.time.Duration.Companion.seconds

/**
 * Needs libdave in ./lib. Files for /play go in ./sounds.
 * With `discord.workers` set, each voice channel gets its own bot.
 */
@Component
class VoiceCommands(private val voice: Voice, private val workers: Workers) {
    private val sounds = Path.of("sounds").toAbsolutePath().normalize()

    @GuildOnly
    @Command("join", "Join your voice channel")
    suspend fun join(context: CommandContext) = if (connect(context) == null) refusal(context) else "Joined."

    @GuildOnly
    @Command("leave", "Leave the voice channel")
    suspend fun leave(context: CommandContext): String {
        val worker = workers.find(context) ?: return "No bot is in your channel."
        voice.of(worker).leave(context.guildId!!)
        return "Left."
    }

    @GuildOnly
    @Command("play", "Play a file from the sounds folder")
    suspend fun play(context: CommandContext, @Option("File name") name: String): String {
        // Only files that really are inside the folder, whatever was typed.
        val file = sounds.resolve(name).normalize()
        if (!file.startsWith(sounds) || !file.isRegularFile()) return "There is no sound called that."
        val connection = connect(context) ?: return refusal(context)
        connection.enqueue(AudioSource.file(file))
        return if (connection.queued == 0) "Playing." else "Queued."
    }

    @Autocomplete("play", "name")
    fun suggestSound(input: String): List<String> {
        if (!Files.isDirectory(sounds)) return emptyList()
        return sounds.listDirectoryEntries().map { it.name }
            .filter { it.contains(input, ignoreCase = true) }.sorted().take(25)
    }

    @GuildOnly
    @Command("beep", "Play a short tone (needs ffmpeg)")
    suspend fun beep(context: CommandContext): String {
        val connection = connect(context) ?: return refusal(context)
        connection.enqueue(AudioSource.tone(length = 1.seconds))
        return "Beep."
    }

    @GuildOnly
    @Command("skip", "Skip the current sound")
    fun skip(context: CommandContext): String {
        current(context)?.skip()
        return "Skipped."
    }

    @GuildOnly
    @Command("stop", "Stop and clear the queue")
    fun stop(context: CommandContext): String {
        current(context)?.stop()
        return "Stopped."
    }

    /** Records only the person who asked, so nobody is recorded without knowing. */
    @GuildOnly
    @Ephemeral
    @Command("record", "Record your own voice")
    suspend fun record(context: CommandContext, @Range(1, 30) @Option("Seconds") seconds: Int = 10) {
        val connection = connect(context, deaf = false) ?: return context.reply(refusal(context))
        context.defer()
        val file = Files.createTempFile("kiwi-record", ".ogg")
        try {
            val recording = connection.record(context.user.id, file)
            delay(seconds.seconds)
            recording.stop()
            context.reply(message {
                content = "Your recording:"
                file("recording.ogg", Files.readAllBytes(file))
            })
        } finally {
            file.deleteIfExists()
        }
    }

    private suspend fun connect(context: CommandContext, deaf: Boolean = true): VoiceConnection? {
        val worker = workers.claim(context) ?: return null
        return voice.of(worker).join(context, deaf)
    }

    private fun current(context: CommandContext) =
        workers.find(context)?.let { voice.of(it).connection(context.guildId!!) }

    private fun refusal(context: CommandContext) =
        if (workers.channelOf(context) == null) "Join a voice channel first." else "Every voice bot is busy."
}

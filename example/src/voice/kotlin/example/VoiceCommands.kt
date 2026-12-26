package example

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.discord.Autocomplete
import io.github.kiwiwhale.kiwi.discord.Command
import io.github.kiwiwhale.kiwi.discord.CommandContext
import io.github.kiwiwhale.kiwi.discord.Ephemeral
import io.github.kiwiwhale.kiwi.discord.GuildOnly
import io.github.kiwiwhale.kiwi.discord.Option
import io.github.kiwiwhale.kiwi.discord.Range
import io.github.kiwiwhale.kiwi.discord.message
import io.github.kiwiwhale.kiwi.voice.AudioSource
import io.github.kiwiwhale.kiwi.voice.Voice
import kotlinx.coroutines.delay
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.deleteIfExists
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.time.Duration.Companion.seconds

/** Needs libdave in ./lib. Files for /play go in ./sounds. */
@Component
class VoiceCommands(private val voice: Voice) {
    private val sounds = Path.of("sounds").toAbsolutePath().normalize()

    @GuildOnly
    @Command("join", "Join your voice channel")
    suspend fun join(context: CommandContext) =
        if (voice.join(context) == null) "Join a voice channel first." else "Joined."

    @GuildOnly
    @Command("leave", "Leave the voice channel")
    suspend fun leave(context: CommandContext): String {
        voice.leave(context.guildId!!)
        return "Left."
    }

    @GuildOnly
    @Command("play", "Play a file from the sounds folder")
    suspend fun play(context: CommandContext, @Option("File name") name: String): String {
        // Only files that really are inside the folder, whatever was typed.
        val file = sounds.resolve(name).normalize()
        if (!file.startsWith(sounds) || !file.isRegularFile()) return "There is no sound called that."
        val connection = voice.join(context) ?: return "Join a voice channel first."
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
        val connection = voice.join(context) ?: return "Join a voice channel first."
        connection.enqueue(AudioSource.tone(length = 1.seconds))
        return "Beep."
    }

    @GuildOnly
    @Command("skip", "Skip the current sound")
    fun skip(context: CommandContext): String {
        voice.connection(context.guildId!!)?.skip()
        return "Skipped."
    }

    @GuildOnly
    @Command("stop", "Stop and clear the queue")
    fun stop(context: CommandContext): String {
        voice.connection(context.guildId!!)?.stop()
        return "Stopped."
    }

    /** Records only the person who asked, so nobody is recorded without knowing. */
    @GuildOnly
    @Ephemeral
    @Command("record", "Record your own voice")
    suspend fun record(context: CommandContext, @Range(1, 30) @Option("Seconds") seconds: Int = 10) {
        val connection = voice.join(context, deaf = false)
            ?: return context.reply("Join a voice channel first.")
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
}

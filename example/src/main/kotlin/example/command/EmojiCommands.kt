package example.command

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Choices
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Option
import io.github.kiwiwhale.kiwi.discord.emoji.Emojis

/** The images in `resources/emojis` become the bot's own emojis at startup. */
@Component
class EmojiCommands(private val emojis: Emojis) {

    @Command("kiwi", "Says hello with one of the bot's own emojis")
    fun kiwi(@Option("Which one") @Choices("bird", "slice") kind: String = "bird"): String {
        val emoji = when (kind) {
            "slice" -> emojis.of("kiwi_slice")
            else -> emojis.of("kiwi_bird")
        }
        // Null until the upload is done, or when it failed.
        return "${emoji ?: "🥝"} Kiwi!"
    }
}

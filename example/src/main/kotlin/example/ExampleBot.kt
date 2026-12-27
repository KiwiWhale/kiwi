package example

import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.discord.bot.DiscordConfig
import io.github.kiwiwhale.kiwi.discord.message.Markdown
import io.github.kiwiwhale.kiwi.kiwi

@KiwiApplication
class ExampleBot

fun DiscordConfig.features() {
    activity = "with kiwi"
    helpCommand = true
    commands {
        slash("echo", "Repeat after me") {
            val text = string("text", "What to say").length(max = 200)
            execute { Markdown.escape(this[text]) }
        }
    }
}

fun main() = kiwi<ExampleBot> { features() }

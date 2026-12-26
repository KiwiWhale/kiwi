package example

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.Profile
import io.github.kiwiwhale.kiwi.discord.TextCommand
import io.github.kiwiwhale.kiwi.discord.TextContext

// Run with kiwi.profile=text after turning on Message Content Intent in the developer portal.
@Profile("text")
@Component
class ChatCommands {
    @TextCommand("ping")
    fun ping() = "pong"

    @TextCommand("say")
    fun say(context: TextContext, text: String) = "${context.user.username}: $text"
}

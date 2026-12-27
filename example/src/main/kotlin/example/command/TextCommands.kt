package example.command

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Profile
import io.github.kiwiwhale.kiwi.discord.annotation.TextCommand
import io.github.kiwiwhale.kiwi.discord.context.TextContext

// Run with kiwi.profile=text after turning on Message Content Intent in the developer portal.
@Profile("text")
@Component
class ChatCommands {
    @TextCommand("ping")
    fun ping() = "pong"

    @TextCommand("say")
    fun say(context: TextContext, text: String) = "${context.user.username}: $text"
}

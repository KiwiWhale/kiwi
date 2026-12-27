package mybot.command

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.GuildOnly
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.settings
import io.github.kiwiwhale.kiwi.discord.context.updateSettings
import io.github.kiwiwhale.kiwi.discord.entity.Permission

/** What each server can change. */
data class ServerSettings(val greeting: String = "Hello")

@Component
class Commands {
    @Command("ping", "Check that the bot is alive")
    fun ping() = "pong"

    @Command("hello", "Say hello")
    fun hello(context: CommandContext) =
        "${context.settings<ServerSettings>().greeting}, ${context.user.username}!"

    @GuildOnly
    @RequirePermission(Permission.MANAGE_GUILD)
    @Command("greeting", "Change the greeting of this server")
    fun greeting(context: CommandContext, text: String): String {
        context.updateSettings<ServerSettings> { it.copy(greeting = text) }
        return context.t("greeting.saved")
    }
}

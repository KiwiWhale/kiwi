package mybot

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.discord.Command
import io.github.kiwiwhale.kiwi.discord.CommandContext
import io.github.kiwiwhale.kiwi.discord.GuildOnly
import io.github.kiwiwhale.kiwi.discord.Permission
import io.github.kiwiwhale.kiwi.discord.RequirePermission
import io.github.kiwiwhale.kiwi.discord.settings
import io.github.kiwiwhale.kiwi.discord.updateSettings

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

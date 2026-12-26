package example

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.Every
import io.github.kiwiwhale.kiwi.Log
import io.github.kiwiwhale.kiwi.OnStop
import io.github.kiwiwhale.kiwi.discord.ActivityType
import io.github.kiwiwhale.kiwi.discord.DiscordBot
import io.github.kiwiwhale.kiwi.discord.GuildJoin
import io.github.kiwiwhale.kiwi.discord.Ready
import io.github.kiwiwhale.kiwi.discord.Subscribe

@Component
class Listeners(private val bot: DiscordBot) {
    private val log = Log("example")

    @Subscribe
    fun ready(event: Ready) = log.info("Logged in as ${event.user.username}")

    @Subscribe
    fun joined(event: GuildJoin) = log.info("Added to ${event.name}")

    @Every("10m", initialDelay = "1m")
    suspend fun showServerCount() = bot.presence("${bot.guildCount} servers", ActivityType.WATCHING)

    @OnStop
    fun goodbye() = log.info("Bye")
}

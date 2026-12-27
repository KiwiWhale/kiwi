package example.listener

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Every
import io.github.kiwiwhale.kiwi.annotation.OnStop
import io.github.kiwiwhale.kiwi.discord.annotation.Subscribe
import io.github.kiwiwhale.kiwi.discord.bot.ActivityType
import io.github.kiwiwhale.kiwi.discord.bot.DiscordBot
import io.github.kiwiwhale.kiwi.discord.event.GuildJoin
import io.github.kiwiwhale.kiwi.discord.event.Ready
import io.github.kiwiwhale.kiwi.log.Log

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

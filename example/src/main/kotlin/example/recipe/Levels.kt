package example.recipe

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Profile
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.GuildOnly
import io.github.kiwiwhale.kiwi.discord.annotation.Subscribe
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.event.MessageCreate
import io.github.kiwiwhale.kiwi.store.Store
import io.github.kiwiwhale.kiwi.time.KiwiTime
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt

@Profile("recipes")
@Component
class Levels(private val store: Store, private val client: DiscordClient) {
    private val lastCounted = ConcurrentHashMap<String, Long>()

    // One message a minute counts, so that flooding doesn't pay.
    @Subscribe
    suspend fun count(event: MessageCreate) {
        val guild = event.message.guildId ?: return
        val author = event.message.author?.takeUnless { it.bot } ?: return
        val key = "xp:$guild:${author.id}"
        val now = KiwiTime.System.nanos()
        val last = lastCounted[key]
        if (last != null && now - last < 60_000_000_000) return
        lastCounted[key] = now

        val xp = store.increment(key, 10)
        if (level(xp) > level(xp - 10)) {
            client.send(event.message.channelId, "<@${author.id}> reached level ${level(xp)}!")
        }
    }

    @Command("rank", "Your level in this server")
    @GuildOnly
    fun rank(context: CommandContext): String {
        val xp = store.getLong("xp:${context.guildId}:${context.user.id}")
        return "Level ${level(xp)} with $xp XP."
    }

    @Command("leaderboard", "The ten most active members")
    @GuildOnly
    fun leaderboard(context: CommandContext): String {
        val prefix = "xp:${context.guildId}:"
        val top = store.keys(prefix).map { it.removePrefix(prefix) to store.getLong(it) }
            .sortedByDescending { it.second }.take(10)
        if (top.isEmpty()) return "Nobody has any XP yet."
        return top.withIndex().joinToString("\n") { [place, entry] ->
            "${place + 1}. <@${entry.first}>: level ${level(entry.second)}"
        }
    }

    private fun level(xp: Long) = sqrt(xp / 100.0).toInt()
}

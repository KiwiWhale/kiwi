package example.recipe

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Profile
import io.github.kiwiwhale.kiwi.annotation.Task
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Range
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.scheduling.Tasks
import io.github.kiwiwhale.kiwi.store.Store
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

@Profile("recipes")
@Component
class Giveaway(private val store: Store, private val tasks: Tasks, private val client: DiscordClient) {
    @Command("giveaway", "Draw a winner after a while")
    @RequirePermission(Permission.MANAGE_GUILD)
    suspend fun start(context: CommandContext, prize: String, @Range(min = 1, max = 10_080) minutes: Int) {
        val channel = context.channelId ?: return
        val id = UUID.randomUUID().toString().take(8)
        context.reply(message {
            content = "**$prize** goes to one of you in $minutes minutes."
            row { button("giveaway:$id", "Enter") }
        })
        // Saved with the task, so the draw still happens after a restart.
        tasks.after(minutes.minutes, ::draw, channel, id, prize)
    }

    @Button("giveaway:{id}")
    suspend fun enter(context: ComponentContext, id: String) {
        store["giveaway:$id:${context.user.id}"] = true
        context.reply("You are in. Good luck!", ephemeral = true)
    }

    @Task
    suspend fun draw(channel: String, id: String, prize: String) {
        val prefix = "giveaway:$id:"
        val entries = store.keys(prefix)
        val winner = entries.randomOrNull()?.removePrefix(prefix)
        client.send(channel, if (winner == null) "Nobody entered for $prize." else "<@$winner> wins **$prize**!")
        entries.forEach(store::remove)
    }
}

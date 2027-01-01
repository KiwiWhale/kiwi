package example.recipe

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Profile
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Cooldown
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.message.ButtonStyle
import io.github.kiwiwhale.kiwi.discord.message.message

@Profile("recipes")
@Component
class Tickets(private val client: DiscordClient) {
    @Command("tickets", "Put the ticket button in this channel")
    @RequirePermission(Permission.MANAGE_CHANNELS)
    fun panel() = message {
        content = "Need help? Open a ticket and only you and the staff will see it."
        row { button("ticket:open", "Open a ticket", ButtonStyle.PRIMARY) }
    }

    @Button("ticket:open")
    @Cooldown(60)
    suspend fun open(context: ComponentContext) {
        val channel = context.channelId ?: return
        val thread = client.createThread(channel, "ticket-${context.user.username}", private = true)
        client.addThreadMember(thread.id, context.user.id)
        client.send(thread.id, message {
            content = "<@${context.user.id}>, what can we help with?"
            row { button("ticket:close", "Close", ButtonStyle.DANGER) }
        })
        context.reply("Your ticket: <#${thread.id}>", ephemeral = true)
    }

    @Button("ticket:close")
    suspend fun close(context: ComponentContext) {
        val thread = context.channelId ?: return
        context.reply("Closed by <@${context.user.id}>.")
        client.editThread(thread, archived = true, locked = true)
    }
}

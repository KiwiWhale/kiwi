package example.recipe

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Profile
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Ephemeral
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.annotation.Subscribe
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.updateSettings
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.channel.TextChannel
import io.github.kiwiwhale.kiwi.discord.event.MemberJoin
import io.github.kiwiwhale.kiwi.discord.settings.GuildSettings

data class WelcomeSettings(val channelId: String = "", val message: String = "Welcome, {user}!")

@Profile("recipes")
@Component
class Welcome(private val client: DiscordClient, private val settings: GuildSettings) {
    @Ephemeral
    @Command("welcome", "Greet new members in a channel")
    @RequirePermission(Permission.MANAGE_GUILD)
    fun setup(context: CommandContext, channel: TextChannel, message: String = "Welcome, {user}!"): String {
        context.updateSettings<WelcomeSettings> { WelcomeSettings(channel.id, message) }
        return "New members are greeted in <#${channel.id}>."
    }

    @Subscribe
    suspend fun joined(event: MemberJoin) {
        val saved = settings.get(WelcomeSettings::class, event.guildId)
        if (saved.channelId.isEmpty()) return
        client.send(saved.channelId, saved.message.replace("{user}", "<@${event.member.user.id}>"))
    }
}

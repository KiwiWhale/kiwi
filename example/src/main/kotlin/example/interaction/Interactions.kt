package example.interaction

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.action.kick
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.purge
import io.github.kiwiwhale.kiwi.discord.action.reply
import io.github.kiwiwhale.kiwi.discord.action.timeout
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Ephemeral
import io.github.kiwiwhale.kiwi.discord.annotation.GuildOnly
import io.github.kiwiwhale.kiwi.discord.annotation.InvokerOnly
import io.github.kiwiwhale.kiwi.discord.annotation.Modal
import io.github.kiwiwhale.kiwi.discord.annotation.Range
import io.github.kiwiwhale.kiwi.discord.annotation.RequireBotPermission
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.annotation.Select
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.message.ButtonStyle
import io.github.kiwiwhale.kiwi.discord.message.Colors
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlin.time.Duration.Companion.minutes

@Component
class MenuCommands {
    @Command("color", "Choose a color")
    fun color() = message {
        content = "Which color do you like?"
        stringSelect("color", placeholder = "Colors") {
            option("green", "Green")
            option("brown", "Brown")
        }
    }

    @Select("color")
    suspend fun chosen(context: ComponentContext, values: List<String>) = context.update {
        content = "You chose ${values.first()}."
    }

    @Command("feedback", "Send feedback")
    suspend fun feedback(context: CommandContext) = context.showModal("feedback", "Feedback") {
        short("title", "Title")
        paragraph("body", "What happened?", required = false)
    }

    @Ephemeral
    @Modal("feedback")
    fun submitted(title: String, body: String?) = "Thanks! Received \"$title\"."
}

@Component
class CardCommands {
    @Command("card", "Show a Components V2 card")
    fun card(context: CommandContext) = message {
        container(accent = Colors.KIWI) {
            text("## kiwi card\nHello, ${context.user.displayName}!")
            separator()
            section("Wave back at the bot.") { button("wave", "Wave") }
        }
    }

    @Button("wave")
    fun wave(context: ComponentContext) = message {
        content = "👋 ${context.user.displayName}"
        ephemeral = true
    }
}

@Component
class ReportCommands {
    @Command("report", "Get a text report")
    fun report() = message {
        content = "Here is your report."
        file("report.txt", "All systems are fine.")
    }
}

@Component
class ModerationCommands(private val client: DiscordClient) {
    @GuildOnly
    @Ephemeral
    @RequirePermission(Permission.MANAGE_MESSAGES)
    @RequireBotPermission(Permission.MANAGE_MESSAGES, Permission.READ_MESSAGE_HISTORY)
    @Command("admin clear", "Delete recent messages")
    suspend fun clear(context: CommandContext, @Range(min = 1, max = 100) count: Int) {
        if (!context.confirm("Delete the last $count messages?", ephemeral = true)) return
        val deleted = client.purge(context.channelId!!, count)
        context.reply("Deleted $deleted messages.", ephemeral = true)
    }

    @GuildOnly
    @RequirePermission(Permission.MODERATE_MEMBERS)
    @RequireBotPermission(Permission.MODERATE_MEMBERS)
    @Ephemeral
    @Command("admin mute", "Time a member out")
    suspend fun mute(context: CommandContext, member: Member, @Range(min = 1, max = 40320) minutes: Int): String {
        client.timeout(context.guildId!!, member.user.id, minutes.minutes, reason = "by ${context.user.username}")
        return "${member.displayName} is muted for $minutes minutes."
    }

    @GuildOnly
    @Ephemeral
    @RequirePermission(Permission.KICK_MEMBERS)
    @Command("admin kick", "Kick a member")
    fun askKick(member: Member) = message {
        content = "Kick ${member.displayName}?"
        row {
            button("kick:${member.user.id}", "Kick", ButtonStyle.DANGER)
        }
    }

    @InvokerOnly
    @RequirePermission(Permission.KICK_MEMBERS)
    @RequireBotPermission(Permission.KICK_MEMBERS)
    @Button("kick:{target}")
    suspend fun confirmKick(context: ComponentContext, target: String) {
        client.kick(context.guildId!!, target)
        context.update { content = "Done." }
    }
}

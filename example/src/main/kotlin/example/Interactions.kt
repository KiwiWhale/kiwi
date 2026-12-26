package example

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.discord.Button
import io.github.kiwiwhale.kiwi.discord.ButtonStyle
import io.github.kiwiwhale.kiwi.discord.Command
import io.github.kiwiwhale.kiwi.discord.CommandContext
import io.github.kiwiwhale.kiwi.discord.ComponentContext
import io.github.kiwiwhale.kiwi.discord.DiscordClient
import io.github.kiwiwhale.kiwi.discord.Ephemeral
import io.github.kiwiwhale.kiwi.discord.GuildOnly
import io.github.kiwiwhale.kiwi.discord.InvokerOnly
import io.github.kiwiwhale.kiwi.discord.Member
import io.github.kiwiwhale.kiwi.discord.Modal
import io.github.kiwiwhale.kiwi.discord.Permission
import io.github.kiwiwhale.kiwi.discord.RequirePermission
import io.github.kiwiwhale.kiwi.discord.Select
import io.github.kiwiwhale.kiwi.discord.message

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
    @Button("kick:{target}")
    suspend fun confirmKick(context: ComponentContext, target: String) {
        client.kick(context.guildId!!, target)
        context.update { content = "Done." }
    }
}

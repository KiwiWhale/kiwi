package example

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.discord.Colors
import io.github.kiwiwhale.kiwi.discord.Command
import io.github.kiwiwhale.kiwi.discord.CommandContext
import io.github.kiwiwhale.kiwi.discord.DiscordBot
import io.github.kiwiwhale.kiwi.discord.Ephemeral
import io.github.kiwiwhale.kiwi.discord.GuildOnly
import io.github.kiwiwhale.kiwi.discord.Localized
import io.github.kiwiwhale.kiwi.discord.Modal
import io.github.kiwiwhale.kiwi.discord.message

@Component
class ServerCommands(private val bot: DiscordBot) {
    @GuildOnly
    @Command("server", "About this server")
    @Localized("ko", "서버", "이 서버 정보")
    fun server(context: CommandContext) = message {
        val id = context.guildId!!
        val guild = bot.cache.guild(id)
        embed {
            title = guild?.name ?: "This server"
            color = Colors.KIWI
            field("Members", "${guild?.memberCount ?: "?"}", inline = true)
            field("Channels", "${bot.cache.channels(id).size}", inline = true)
            field("Roles", "${bot.cache.roles(id).size}", inline = true)
        }
    }

    @Command("poll", "Start a poll")
    @Localized("ko", "투표", "투표 만들기")
    fun poll(@Localized("ko", "질문") question: String) = message {
        poll(question) {
            answer("Yes", "👍")
            answer("No", "👎")
        }
    }

    @Command("survey", "Answer a short survey")
    suspend fun survey(context: CommandContext) = context.showModal("survey", "Survey") {
        select("language", "Favorite language") {
            option("kotlin", "Kotlin")
            option("java", "Java")
            option("other", "Other")
        }
        radio("experience", "Experience") {
            option("new", "Just started")
            option("some", "A few years")
        }
        checkbox("again", "Ask me again later")
    }

    @Ephemeral
    @Modal("survey")
    fun answered(language: List<String>, experience: String, again: Boolean) =
        "Got it: ${language.first()}, $experience" + if (again) " (will ask again)" else ""
}

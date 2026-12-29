package example.command

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Field
import io.github.kiwiwhale.kiwi.discord.annotation.GuildOnly
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.context.settings
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.message.ButtonStyle
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** Values a button carries: no id to build or parse. */
data class Vote(val topic: String, val agree: Boolean)

enum class Drink { COFFEE, GREEN_TEA, KIWI_JUICE }

@JvmInline
value class Bet(val coins: Int) {
    init {
        require(coins in 1..100) { "bet 1 to 100 coins" }
    }
}

data class ClubSettings(
    @Field("환영 인사") val greeting: String = "반가워요!",
    @Field("도배 방지 간격") val slowdown: Duration = 1.minutes,
    @Field("금지어") val blocked: List<String> = emptyList(),
    @Field("환영 인사 켜기") val welcome: Boolean = true,
)

@Component
class TypedCommands {
    @Command("vote", "Ask for a yes or no")
    fun vote(topic: String) = message {
        content = topic
        row {
            button(Vote(topic.take(50), agree = true), "찬성", ButtonStyle.SUCCESS)
            button(Vote(topic.take(50), agree = false), "반대", ButtonStyle.DANGER)
        }
    }

    @Button
    suspend fun voted(context: ComponentContext, vote: Vote) =
        context.reply("${vote.topic}: ${if (vote.agree) "찬성" else "반대"}", ephemeral = true)

    @Command("drink", "Pick a drink")
    suspend fun drink(context: CommandContext) {
        val drink = context.choose<Drink>("뭐 마실래요?") ?: return
        context.reply("$drink 준비할게요.")
    }

    @Command("timer", "Ring after a while")
    fun timer(after: Duration) = "$after 뒤에 알려 주는 것으로 할게요."

    @Command("bet", "Bet some coins")
    fun bet(amount: Bet) = "${amount.coins}코인을 걸었어요."

    @GuildOnly
    @RequirePermission(Permission.MANAGE_GUILD)
    @Command("setup", "Change the club settings")
    suspend fun setup(context: CommandContext) {
        context.editSettings<ClubSettings>("모임 설정") ?: return
        context.reply("저장했어요.", ephemeral = true)
    }

    @Command("greeting", "Show the saved greeting")
    fun greeting(context: CommandContext) = context.settings<ClubSettings>().greeting
}

package example.command

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Default
import io.github.kiwiwhale.kiwi.discord.annotation.Field
import io.github.kiwiwhale.kiwi.discord.context.CommandContext

enum class Team { DESIGN, SERVER, COMMUNITY }

// Seven inputs: kiwi asks five, then two more after a button.
data class Application(
    @Field("이름") @Default("{name}") val name: String,
    @Field("나이") val age: Int,
    @Field("지원 분야") val team: Team,
    @Field("자기소개", long = true) val bio: String,
    @Field("지원 동기", long = true) val reason: String,
    @Field("가능한 시간") val hours: String?,
    @Field("규칙에 동의합니다") val agreed: Boolean,
)

@Component
class ApplyCommands {
    @Command("apply", "Apply to the team")
    suspend fun apply(context: CommandContext) {
        val application = context.form<Application>("팀 지원서") ?: return
        context.reply("${application.name}님, ${application.team} 지원 잘 받았어요.")
    }
}

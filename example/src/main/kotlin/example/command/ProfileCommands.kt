package example.command

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Default
import io.github.kiwiwhale.kiwi.discord.annotation.Field
import io.github.kiwiwhale.kiwi.discord.annotation.Placeholder
import io.github.kiwiwhale.kiwi.discord.context.CommandContext

data class Profile(
    @Field("이름") @Default("{name}") @Placeholder("이름을 입력해주세요.") val name: String,
    @Field("좋아하는 것") @Placeholder("예: 키위") val favorite: String,
    @Field("자기소개", long = true) val bio: String?,
)

@Component
class ProfileCommands {
    @Command("profile", "Introduce yourself")
    suspend fun profile(context: CommandContext) {
        val profile = context.form<Profile>("프로필") ?: return
        context.reply {
            embed {
                title = profile.name
                field("좋아하는 것", profile.favorite)
                field("자기소개", profile.bio ?: "-")
            }
        }
    }
}

package example.command

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Default
import io.github.kiwiwhale.kiwi.discord.annotation.Field
import io.github.kiwiwhale.kiwi.discord.annotation.Options
import io.github.kiwiwhale.kiwi.discord.annotation.Placeholder
import io.github.kiwiwhale.kiwi.discord.annotation.Remember
import io.github.kiwiwhale.kiwi.discord.annotation.Variable
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.fill
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.store.Store

@Remember
data class Profile(
    @Field("이름") @Default("{name}") @Placeholder("이름을 입력해주세요.") val name: String,
    @Field("좋아하는 것") @Options("favorites") @Placeholder("골라 주세요") val favorite: String,
    @Field("자기소개", long = true) val bio: String?,
)

@Component
class ProfileCommands(private val store: Store) {
    @Options("favorites")
    fun favorites() = listOf("키위", "망고", "딸기")

    @Variable("visits")
    fun visits(user: User) = store.getInt("visits.${user.id}")

    @Command("profile", "Introduce yourself")
    suspend fun profile(context: CommandContext) {
        val profile = context.form<Profile>("{name}님의 프로필") ?: return
        store.increment("visits.${context.user.id}")
        val note = context.fill("{name}님이 {visits}번 작성")
        context.reply {
            embed {
                title = profile.name
                field("좋아하는 것", profile.favorite)
                field("자기소개", profile.bio ?: "-")
                footer = note
            }
        }
    }
}

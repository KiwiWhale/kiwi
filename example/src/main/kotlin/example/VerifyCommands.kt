package example

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.Config
import io.github.kiwiwhale.kiwi.Store
import io.github.kiwiwhale.kiwi.discord.Command
import io.github.kiwiwhale.kiwi.discord.CommandContext
import io.github.kiwiwhale.kiwi.discord.Cooldown
import io.github.kiwiwhale.kiwi.discord.Ephemeral
import io.github.kiwiwhale.kiwi.discord.GuildOnly
import io.github.kiwiwhale.kiwi.discord.askDm
import io.github.kiwiwhale.kiwi.discord.dm
import java.security.SecureRandom
import kotlin.time.Duration.Companion.minutes

/** `verify.role` in kiwi.properties is the id of the role to give. */
@Config("verify")
class VerifySettings(val role: String? = null)

@Component
class VerifyCommands(private val settings: VerifySettings, private val store: Store) {
    private val random = SecureRandom()

    @GuildOnly
    @Cooldown(60)
    @Ephemeral
    @Command("verify", "Verify yourself with a code sent by direct message")
    suspend fun verify(context: CommandContext): String {
        val code = "%06d".format(random.nextInt(1_000_000))
        var question = context.t("verify.ask", "code" to code)
        for (left in 2 downTo 0) {
            val answer = context.askDm(question, timeout = 3.minutes) ?: return context.t("verify.noAnswer")
            if (answer.trim() == code) return accept(context)
            question = context.t("verify.wrong", "left" to left)
        }
        context.dm(context.t("verify.failed"))
        return context.t("verify.failed")
    }

    private suspend fun accept(context: CommandContext): String {
        val guild = context.guildId!!
        settings.role?.let { context.client.addRole(guild, context.user.id, it, reason = "Verified") }
        store["verified.$guild.${context.user.id}"] = "true"
        context.dm(context.t("verify.done"))
        return context.t("verify.done")
    }
}

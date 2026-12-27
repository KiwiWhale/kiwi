package textfeatures

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.discord.action.kick
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Cooldown
import io.github.kiwiwhale.kiwi.discord.annotation.ExceptionHandler
import io.github.kiwiwhale.kiwi.discord.annotation.Guard
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.annotation.RequireRole
import io.github.kiwiwhale.kiwi.discord.annotation.TextCommand
import io.github.kiwiwhale.kiwi.discord.context.CallContext
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.TextContext
import io.github.kiwiwhale.kiwi.discord.context.askDm
import io.github.kiwiwhale.kiwi.discord.context.dm
import io.github.kiwiwhale.kiwi.discord.context.settings
import io.github.kiwiwhale.kiwi.discord.context.updateSettings
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.guard.GuardCheck
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@KiwiApplication
class ChatBot

enum class Mood { CALM, LOUD }

data class Welcome(
    val greeting: String = "Hello",
    val count: Int = 0,
    val on: Boolean = false,
    val delay: Duration = 5.seconds,
    val mood: Mood = Mood.CALM,
    val words: List<String> = emptyList(),
    val numbers: Set<Long> = emptySet(),
    val channel: String? = null,
)

@Target(AnnotationTarget.FUNCTION)
@Guard(VipCheck::class)
annotation class Vip(val level: Int)

@Component
class VipCheck : GuardCheck<Vip> {
    override suspend fun refuse(context: CallContext, annotation: Vip): String? =
        if (context.user.id.toInt() >= annotation.level) null else "VIP ${annotation.level} only"
}

class Oops : RuntimeException("oops")

@Component
class ChatCommands {
    @Command("show", "Show the settings")
    fun show(context: CommandContext) = context.settings<Welcome>().toString()

    @TextCommand("show")
    fun showText(context: TextContext) = context.settings<Welcome>().toString()

    @TextCommand("setup")
    fun setup(context: CallContext): String {
        context.updateSettings<Welcome> {
            Welcome("안녕", it.count + 1, true, 2.minutes, Mood.LOUD, listOf("a,b", "c"), setOf(1L, 2L), "300")
        }
        return "saved"
    }

    @TextCommand("ping")
    fun ping() = "pong"

    @TextCommand("add")
    fun add(a: Int, b: Int = 10) = "${a + b}"

    @TextCommand("echo")
    fun echo(text: String) = text

    @TextCommand("warn")
    fun warn(target: User, reason: String?) = "${target.username}: ${reason ?: "none"}"

    @TextCommand("mood")
    fun mood(mood: Mood, note: String = "-") = "$mood $note"

    @TextCommand("tag add")
    fun tagAdd(name: String, body: String) = "[$name] $body"

    @TextCommand("tag")
    fun tag(name: String) = "tag $name"

    @Vip(500)
    @TextCommand("lounge")
    fun lounge() = "welcome"

    @Vip(500)
    @Command("club", "VIP only")
    fun club() = "welcome"

    @RequireRole("Mod", "77")
    @TextCommand("mod")
    fun mod() = "ok"

    @RequireRole("Mod")
    @Command("modslash", "Moderators only")
    fun modSlash() = "ok"

    @RequirePermission(Permission.KICK_MEMBERS)
    @TextCommand("kick")
    fun kick() = "kicked"

    @Cooldown(60)
    @TextCommand("daily")
    fun daily() = "ok"

    @TextCommand("oops")
    fun oops(): String = throw Oops()

    @TextCommand("whisper")
    suspend fun whisper(context: CallContext, text: String) = if (context.dm(text)) "sent" else "closed"

    @Command("tell", "Message someone")
    suspend fun tell(context: CommandContext, to: User, text: String) =
        if (context.dm(text, to)) "sent" else "closed"

    @TextCommand("colour")
    suspend fun colour(context: CallContext) = context.askDm("Which colour?")?.let { "You said $it" } ?: "no answer"

    @TextCommand("boom")
    fun boom(): String = throw UnsupportedOperationException("boom")
}

@Component
class ChatErrors {
    @ExceptionHandler
    fun oops(error: Oops, context: CallContext) = "caught for ${context.user.username}"
}

class TextTest {
    private val vip = TestUser(id = "900", username = "rich")

    @Test
    fun `runs text commands`() = kiwiTest<ChatBot> {
        assertEquals("pong", say("!ping"))
        assertEquals("pong", say("!PING"))
        assertEquals("pong", say("!ping", TestUser(guildId = null)))
        assertNull(say("ping"))
        assertNull(say("! ping"))
        assertNull(say("!nothing"))
        assertEquals("3", say("!add 1 2"))
        assertEquals("11", say("!add 1"))
        assertEquals("hello  \"big\" world", say("!echo hello  \"big\" world"))
        assertEquals("tag rules", say("!tag rules"))
        assertEquals("[rules] be kind", say("!tag add rules be kind"))
        assertEquals("[two words] x", say("!tag add \"two words\" x"))
        assertEquals("LOUD -", say("!mood loud"))
        val target = TestUser(id = "42", username = "bob")
        assertEquals("bob: being loud", say("!warn <@42> being loud", mentions = listOf(target)))
        assertEquals("bob: none", say("!warn <@!42>", mentions = listOf(target)))
    }

    @Test
    fun `explains how to use a command`() = kiwiTest<ChatBot> {
        assertEquals("Usage: !add <a> [b]", say("!add"))
        assertEquals("Usage: !add <a> [b]", say("!add one"))
        assertEquals("Usage: !add <a> [b]", say("!add 1 2 3"))
        assertEquals("Usage: !warn <target> [reason]", say("!warn nobody"))
    }

    @Test
    fun `uses the configured prefix`() = kiwiTest<ChatBot>(mapOf("discord.prefix" to "?")) {
        assertEquals("pong", say("?ping"))
        assertNull(say("!ping"))
    }

    @Test
    fun `saves settings per server`() = kiwiTest<ChatBot> {
        val before = say("!show")
        assertEquals(Welcome().toString(), before)
        assertEquals("saved", say("!setup"))
        assertEquals("saved", say("!setup"))
        val expected = Welcome("안녕", 2, true, 2.minutes, Mood.LOUD, listOf("a,b", "c"), setOf(1L, 2L), "300")
        assertEquals(expected.toString(), say("!show"))
        assertEquals(expected.toString(), slash("show").content)
        assertEquals(Welcome().toString(), say("!show", TestUser(guildId = "555")))
        assertEquals(Welcome().toString(), say("!show", TestUser(guildId = null)))
        assertEquals("Something went wrong.", say("!setup", TestUser(guildId = null)))
    }

    @Test
    fun `asks the guard of your own`() = kiwiTest<ChatBot> {
        assertEquals("VIP 500 only", say("!lounge"))
        assertEquals("welcome", say("!lounge", vip))
        assertEquals("VIP 500 only", slash("club").content)
        assertEquals("welcome", slash("club", user = vip).content)
    }

    @Test
    fun `lets roles in by name or id`() = kiwiTest<ChatBot> {
        val byName = TestUser(id = "1", roles = listOf(Role("5", "mod")))
        val byId = TestUser(id = "2", roles = listOf(Role("77", "Helpers")))
        val other = TestUser(id = "3", roles = listOf(Role("6", "Member")))
        val admin = TestUser(id = "4", permissions = setOf(Permission.ADMINISTRATOR))
        assertEquals("ok", say("!mod", byName))
        assertEquals("ok", say("!mod", byId))
        assertEquals("ok", say("!mod", admin))
        val refused = say("!mod", other)
        assertEquals(refused, say("!mod", TestUser(id = "8")))
        assertEquals("This can only be used in a server.", say("!mod", TestUser(guildId = null)))
        assertEquals("ok", slash("modslash", user = byName).content)
        assertEquals("ok", slash("modslash", user = admin).content)
        assertEquals(refused, slash("modslash", user = other).content)
    }

    @Test
    fun `checks permissions from the cache`() = kiwiTest<ChatBot> {
        val refused = say("!kick")
        assertEquals("You do not have permission to use this.", refused)
        assertEquals("kicked", say("!kick", TestUser(id = "5", permissions = setOf(Permission.KICK_MEMBERS))))
        val role = Role("9", "Staff", Permission.KICK_MEMBERS.bit)
        assertEquals("kicked", say("!kick", TestUser(id = "6", roles = listOf(role))))
    }

    @Test
    fun `sends direct messages`() = kiwiTest<ChatBot> {
        assertEquals("sent", say("!whisper psst"))
        assertEquals("sent", slash("tell", "to" to TestUser(id = "42"), "text" to "hi").content)
        assertEquals(listOf("psst"), directMessages("100"))
        assertEquals(listOf("hi"), directMessages("42"))
        val closed = """{"message":"Cannot send messages to this user","code":50007}"""
        discord.stub("POST", "/channels/dm-100/messages", closed, status = 403)
        assertEquals("closed", say("!whisper again"))
        discord.stub("POST", "/channels/dm-100/messages", """{"code":50013}""", status = 403)
        assertEquals("Something went wrong.", say("!whisper again"))
    }

    @Test
    fun `waits for the answer in direct messages`() = kiwiTest<ChatBot> {
        coroutineScope {
            val asking = async { say("!colour") }
            assertEquals("Which colour?", awaitDirectMessage("100"))
            say("in a server")
            say("green", TestUser(id = "55", guildId = null))
            say("blue", TestUser(guildId = null))
            assertEquals("You said blue", asking.await())
        }
    }

    @Test
    fun `cools down and handles errors`() = kiwiTest<ChatBot> {
        assertEquals("ok", say("!daily"))
        assertEquals("Try again in 60s.", say("!daily"))
        assertEquals("caught for tester", say("!oops"))
        assertEquals("Something went wrong.", say("!boom"))
    }
}

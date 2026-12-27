package features

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.discord.action.delete
import io.github.kiwiwhale.kiwi.discord.action.kick
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.purge
import io.github.kiwiwhale.kiwi.discord.action.send
import io.github.kiwiwhale.kiwi.discord.action.timeout
import io.github.kiwiwhale.kiwi.discord.annotation.Choices
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Ephemeral
import io.github.kiwiwhale.kiwi.discord.annotation.Length
import io.github.kiwiwhale.kiwi.discord.annotation.OwnerOnly
import io.github.kiwiwhale.kiwi.discord.annotation.Range
import io.github.kiwiwhale.kiwi.discord.annotation.RequireBotPermission
import io.github.kiwiwhale.kiwi.discord.bot.DiscordConfig
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.Webhook
import io.github.kiwiwhale.kiwi.discord.event.GuildJoin
import io.github.kiwiwhale.kiwi.discord.event.GuildLeft
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.discord.message.embed
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.store.Store
import io.github.kiwiwhale.kiwi.test.KiwiTestBot
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.yield
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.nio.file.Files
import kotlin.test.*
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

@KiwiApplication
class FeatureBot

@Component
class FeatureCommands {
    @Command("limits", "Limits")
    fun limits(
        @Range(min = 1, max = 5) amount: Int,
        @Length(min = 2, max = 9) word: String,
        @Choices("red", "blue") color: String,
    ) = "$amount $word $color"

    @RequireBotPermission(Permission.BAN_MEMBERS)
    @Command("guarded", "Needs a bot permission")
    fun guarded() = "ran"

    @OwnerOnly
    @Command("secret", "Owner only")
    fun secret() = "ran"

    @Command("pages", "Pages")
    suspend fun pages(context: CommandContext) =
        context.paginate(listOf("one", "two", "three").map { embed { title = it } }, timeout = 300.milliseconds)

    @Ephemeral
    @Command("layout", "Layout")
    fun layout() = message {
        container(accent = 0x9BD33F) {
            text("title")
            section("body", thumbnail = "https://example.com/a.png")
            section("more") { button("more", "More") }
            separator(large = true)
            gallery("attachment://a.png")
            fileCard("a.png")
            row { button("ok", "OK") }
        }
        file("a.png", byteArrayOf(1))
    }

    @Command("ask", "Ask")
    suspend fun ask(context: CommandContext): String =
        "answer " + context.confirm("Sure?", timeout = 300.milliseconds)
}

class FeatureTest {
    private fun bot(setup: DiscordConfig.() -> Unit = {}, block: suspend KiwiTestBot.() -> Unit) =
        kiwiTest<FeatureBot>(setup = setup, block = block)

    private fun KiwiTestBot.title(index: Int) = discord.calls[index].body!!.substringAfter("\"title\":\"").substringBefore('"')

    @Test
    fun `stores values on disk`() {
        val file = Files.createTempDirectory("kiwi").resolve("data/store.properties")
        Store(file).apply {
            set("name", "키위")
            increment("count")
            increment("count", 4)
        }
        val reloaded = Store(file)
        assertEquals("키위", reloaded["name"])
        assertEquals(5, reloaded.getInt("count"))
        assertEquals(listOf("count", "name"), reloaded.keys())
    }

    @Test
    fun `registers option limits`() = bot {
        val payload = discord.calls.single { it.method == "PUT" }.body!!
        assertContains(payload, "\"min_value\":1,\"max_value\":5")
        assertContains(payload, "\"min_length\":2,\"max_length\":9")
        assertContains(payload, "\"name\":\"blue\",\"value\":\"blue\"")
    }

    @Test
    fun `checks the bot's permissions`() = bot {
        assertEquals("ran", slash("guarded").content)
        botPermissions = setOf(Permission.SEND_MESSAGES)
        assertContains(slash("guarded").content!!, "BAN_MEMBERS")
        assertContains(bot.inviteUrl(), "client_id=1&scope=bot+applications.commands")
    }

    @Test
    fun `limits owner commands`() = bot(setup = { owners.add("7") }) {
        assertContains(slash("secret").content!!, "owner")
        assertEquals("ran", slash("secret", user = TestUser(id = "7")).content)
    }

    @Test
    fun `lists commands in help`() = bot(setup = { helpCommand = true }) {
        val help = slash("help")
        assertContains(help.embeds.single().toString(), "/limits")
        assertTrue(help.ephemeral)
    }

    @Test
    fun `turns pages and removes the buttons`() = bot {
        coroutineScope {
            val run = async { slash("pages") }
            val ids = awaitComponents()
            val clicked = click(ids.last())
            assertContains(clicked.embeds.single().toString(), "two")
            run.await()
        }
        val last = discord.calls.last()
        assertEquals("PATCH", last.method)
        assertContains(last.body!!, "\"components\":[]")
        assertContains(last.body!!, "two")
    }

    @Test
    fun `ignores other users while confirming`() = bot {
        coroutineScope {
            val run = async { slash("ask") }
            val yes = awaitComponents().first()
            assertContains(click(yes, user = TestUser(id = "555"), invoker = TestUser()).content!!, "Only the person")
            click(yes)
            assertEquals("answer true", run.await().content)
        }
    }

    @Test
    fun `gives up waiting for a confirmation`() = bot {
        assertEquals("answer false", slash("ask").content)
    }

    @Test
    fun `purges only recent messages`() = bot {
        val recent = (System.currentTimeMillis() - 1_420_070_400_000) shl 22
        val history = listOf(recent, recent + 1, 5L).joinToString(",", "[", "]") { """{"id":"$it","channel_id":"300"}""" }
        discord.stub("GET", "/channels/300/messages", history)
        val client = component<DiscordClient>()
        assertEquals(2, client.purge("300", 3))
        assertTrue("\"5\"" !in discord.calls.last().body!!)
        client.kick("200", "100", reason = "spam")
        assertEquals("spam", discord.calls.last().reason)
        assertFailsWith<Exception> { client.timeout("200", "100", 29.days) }
    }

    @Test
    fun `tells joins from outages`() = bot {
        val seen = ArrayList<String>()
        bot.subscribe<GuildJoin> { seen += "join ${it.id}" }
        bot.subscribe<GuildLeft> { seen += "left ${it.id}" }
        fun guild(id: String, unavailable: Boolean = false) = JsonObject(
            mapOf("id" to JsonPrimitive(id), "name" to JsonPrimitive("g"), "unavailable" to JsonPrimitive(unavailable)),
        )
        bot.publish("GUILD_CREATE", guild("1"))
        bot.publish("GUILD_DELETE", guild("1", unavailable = true))
        bot.publish("GUILD_CREATE", guild("1"))
        bot.publish("GUILD_DELETE", guild("1"))
        assertEquals(listOf("join 1", "left 1"), seen)
        assertEquals(0, bot.guildCount)
    }

    @Test
    fun `sends layout components`() = bot {
        val response = slash("layout")
        assertEquals(listOf("title", "body", "more"), response.texts)
        assertEquals(listOf("more", "ok"), response.componentIds)
        assertTrue(response.ephemeral)
        val body = response.calls.single().body!!
        assertContains(body, "\"flags\":32832")
        assertTrue("\"embeds\"" !in body && "\"content\":\"\"" !in body)
    }

    @Test
    fun `rejects invalid layouts`() {
        assertFailsWith<KiwiException> { message { content = "a"; text("b") } }
        assertFailsWith<KiwiException> { message { section("a") } }
        assertFailsWith<KiwiException> { message { repeat(41) { separator() } } }
        assertFailsWith<KiwiException> { message { text("a".repeat(3000)); text("a".repeat(1001)) } }
        assertFailsWith<KiwiException> { message { repeat(6) { row { button("$it", "b") } } } }
    }

    @Test
    fun `posts through webhooks without leaking the token`() = bot {
        val webhook = Webhook.fromUrl("https://discord.com/api/webhooks/123/secret-token_1")
        assertEquals("Webhook(123)", webhook.toString())
        assertFailsWith<KiwiException> { Webhook.fromUrl("https://evil.example/api/webhooks/1/t") }
        val client = component<DiscordClient>()
        client.send(webhook, "news", username = "News")
        val call = discord.calls.last()
        assertEquals("/webhooks/123/secret-token_1?wait=true&with_components=true", call.path)
        assertContains(call.body!!, "\"username\":\"News\"")
        discord.stub("DELETE", "/messages/5", "no", status = 404)
        val error = assertFailsWith<DiscordHttpException> { client.delete(webhook, "5") }
        assertTrue("secret-token_1" !in error.message!!)
    }

    @Test
    fun `waits for an event`() = bot {
        coroutineScope {
            val waiting = async { bot.awaitEvent<GuildLeft> { it.id == "2" } }
            yield()
            bot.publish(GuildLeft("1"))
            bot.publish(GuildLeft("2"))
            assertEquals("2", waiting.await()?.id)
        }
    }
}

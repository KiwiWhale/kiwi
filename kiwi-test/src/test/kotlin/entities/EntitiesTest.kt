package entities

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.discord.action.delete
import io.github.kiwiwhale.kiwi.discord.action.kick
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.react
import io.github.kiwiwhale.kiwi.discord.action.reply
import io.github.kiwiwhale.kiwi.discord.action.send
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Post
import io.github.kiwiwhale.kiwi.discord.bot.discord
import io.github.kiwiwhale.kiwi.discord.channel.ForumChannel
import io.github.kiwiwhale.kiwi.discord.channel.TextChannel
import io.github.kiwiwhale.kiwi.discord.channel.VoiceChannel
import io.github.kiwiwhale.kiwi.discord.channel.asKind
import io.github.kiwiwhale.kiwi.discord.channel.typed
import io.github.kiwiwhale.kiwi.discord.client.ChannelMove
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.MessageType
import io.github.kiwiwhale.kiwi.discord.event.MessageCreate
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.test.KiwiTestBot
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@KiwiApplication
class EntitiesBot

@Component
class RoomCommands {
    @Command("room", "Describe a voice channel")
    fun room(room: VoiceChannel) = "${room.name}: ${room.userLimit}"

    @Command("announce", "Post in a text channel")
    suspend fun announce(where: TextChannel): String {
        where.send("news")
        return "sent"
    }
}

class EntitiesTest {
    private fun bot(block: suspend KiwiTestBot.() -> Unit) = kiwiTest<EntitiesBot>(block = block)

    private val guild = """{"id":"10","name":"Kiwi","owner_id":"1","premium_tier":2,"features":["COMMUNITY"],
        "channels":[
          {"id":"20","type":2,"name":"Lounge","user_limit":5,"bitrate":96000},
          {"id":"21","type":15,"name":"help","available_tags":[{"id":"7","name":"Bug","moderated":true}]},
          {"id":"22","type":0,"name":"general","rate_limit_per_user":30}],
        "roles":[{"id":"30","name":"Booster","icon":"abc","tags":{"premium_subscriber":null}}],
        "members":[{"user":{"id":"40","username":"mr"},"premium_since":"2026-01-02T03:04:05+00:00","roles":[]}]}"""

    private fun message(extra: String = "") =
        """{"id":"50","channel_id":"22","guild_id":"10","content":"hi","author":{"id":"40","username":"mr"}$extra}"""

    private suspend fun KiwiTestBot.received(json: String): Message = coroutineScope {
        val next = async(start = CoroutineStart.UNDISPATCHED) { bot.awaitEvent<MessageCreate>() }
        dispatch("MESSAGE_CREATE", json)
        next.await()!!.message
    }

    private fun KiwiTestBot.sent(method: String, path: String) =
        discord.calls.filter { it.method == method && it.path.substringBefore('?') == path }

    @Test
    fun readsServerChannelRoleAndMemberDetails() = bot {
        dispatch("GUILD_CREATE", guild)
        val server = bot.cache.guild("10")!!
        assertEquals(2, server.boostTier)
        assertTrue("COMMUNITY" in server.features)
        assertEquals(5, bot.cache.channel("20")!!.userLimit)
        assertEquals(30, bot.cache.channel("22")!!.slowmodeSeconds)
        assertEquals("Bug", bot.cache.channel("21")!!.availableTags.single().name)
        val role = bot.cache.role("10", "30")!!
        assertTrue(role.isBoosterRole)
        assertTrue(role.iconUrl()!!.contains("abc"))
        val member = bot.cache.member("10", "40")!!
        assertEquals("10", member.guildId)
        assertEquals(2026, member.boostingSince!!.atZone(java.time.ZoneOffset.UTC).year)
    }

    @Test
    fun readsEmbedsButtonsStickersRepliesAndForwards() = bot {
        val message = received(
            message(
                ""","type":19,
                "embeds":[{"title":"T","description":"D","color":255,"fields":[{"name":"a","value":"b","inline":true}]}],
                "components":[{"type":1,"components":[{"type":2,"style":1,"custom_id":"go","label":"Go"}]}],
                "sticker_items":[{"id":"60","name":"wave","format_type":1}],
                "referenced_message":{"id":"49","channel_id":"22","content":"before","author":{"id":"41","username":"x"}},
                "message_snapshots":[{"message":{"content":"elsewhere"}}]""",
            ),
        )
        assertEquals(MessageType.REPLY, message.type)
        assertEquals("T", message.embeds.single().title)
        assertEquals("b", message.embeds.single().fields.single().value)
        assertEquals("go", message.allComponents().single { it.isButton }.customId)
        assertEquals("wave", message.stickers.single().name)
        assertEquals("before", message.referencedMessage!!.content)
        assertEquals("elsewhere", message.forwarded.single().content)
    }

    @Test
    fun actsFromTheObjects() = bot {
        dispatch("GUILD_CREATE", guild)
        val message = received(message())
        message.reply("yo")
        message.react("🥝")
        message.delete()
        bot.cache.channel("22")!!.send("hello")
        bot.cache.member("10", "40")!!.kick("bye")
        assertEquals(2, sent("POST", "/channels/22/messages").size)
        assertTrue("\"message_id\":\"50\"" in sent("POST", "/channels/22/messages").first().body!!)
        assertEquals(1, discord.calls.count { it.method == "PUT" && it.path.startsWith("/channels/22/messages/50/reactions/") })
        assertEquals(1, sent("DELETE", "/channels/22/messages/50").size)
        assertEquals(1, sent("DELETE", "/guilds/10/members/40").size)
    }

    @Test
    fun knowsChannelKinds() = bot {
        dispatch("GUILD_CREATE", guild)
        assertTrue(bot.cache.channel("20")!!.typed is VoiceChannel)
        assertTrue(bot.cache.channel("21")!!.typed is ForumChannel)
        assertNull(bot.cache.channel("22")!!.asKind<VoiceChannel>())
    }

    @Test
    fun takesChannelKindsAsCommandOptions() = bot {
        dispatch("GUILD_CREATE", guild)
        val lounge = Channel("20", "Lounge", 2)
        val general = Channel("22", "general", 0)
        assertEquals("Lounge: 5", slash("room", "room" to lounge).content)
        assertEquals("sent", slash("announce", "where" to general).content)
        assertEquals(1, sent("POST", "/channels/22/messages").size)
        val registered = discord.calls.first { it.method == "PUT" && it.path.endsWith("/commands") }.body!!
        assertTrue("\"channel_types\":[2,13]" in registered, registered)
    }

    @Test
    fun movesChannelsInOneRequest() = bot {
        component<io.github.kiwiwhale.kiwi.discord.client.DiscordClient>().moveChannels("10", listOf(ChannelMove("22", position = 1), ChannelMove("20", parentId = "9", syncPermissions = true)))
        assertEquals(
            """[{"id":"22","position":1},{"id":"20","parent_id":"9","lock_permissions":true}]""",
            sent("PATCH", "/guilds/10/channels").single().body,
        )
    }
}

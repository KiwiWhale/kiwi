package features

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.discord.action.can
import io.github.kiwiwhale.kiwi.discord.action.canModerate
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.react
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.ChannelTypes
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Localized
import io.github.kiwiwhale.kiwi.discord.annotation.Modal
import io.github.kiwiwhale.kiwi.discord.annotation.Subscribe
import io.github.kiwiwhale.kiwi.discord.annotation.UserInstall
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.ModalContext
import io.github.kiwiwhale.kiwi.discord.entity.Attachment
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.ChannelType
import io.github.kiwiwhale.kiwi.discord.entity.Emoji
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.event.ChannelUpdate
import io.github.kiwiwhale.kiwi.discord.event.MemberLeave
import io.github.kiwiwhale.kiwi.discord.event.VoiceStateUpdate
import io.github.kiwiwhale.kiwi.discord.message.Colors
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlin.test.*

@KiwiApplication
class ParityBot

@Component
class ParityCommands {
    @Command("pick", "Pick a channel")
    @Localized("ko", "고르기", "채널 고르기")
    @UserInstall
    fun pick(
        @Localized("ko", "채널", "보낼 곳") @ChannelTypes(ChannelType.TEXT, ChannelType.ANNOUNCEMENT) target: Channel,
    ) = target.name

    @Command("form", "Open a form")
    suspend fun form(context: CommandContext) = context.showModal("survey", "Survey") {
        text("Tell us more.")
        select("colors", "Colors", max = 2) {
            option("red", emoji = "🔴")
            option("blue", emoji = "<:kiwi:123>")
        }
        radio("size", "Size") {
            option("s", "Small")
            option("l", "Large")
        }
        checkbox("agree", "I agree")
        files("shots", "Screenshots", max = 3, types = listOf("image"))
    }

    @Modal("survey")
    fun survey(
        context: ModalContext, colors: List<String>, size: String, agree: Boolean, shots: List<Attachment>,
    ) = "${colors.joinToString("+")} $size $agree ${shots.joinToString { it.filename }} ${context.checked("agree")}"

    @Command("poll", "Ask")
    fun poll() = message {
        poll("Lunch?", multiple = true) {
            answer("Ramen", "🍜")
            answer("Pizza")
        }
    }

    @Command("emoji", "Emoji buttons")
    fun emoji() = message {
        content = "go"
        row { button("go", "", emoji = "🚀") }
    }

    @Button("go")
    fun go() = "went"
}

val seen = mutableListOf<String>()

@Component
class ParityListeners {
    @Subscribe
    fun channel(event: ChannelUpdate) {
        seen += "channel ${event.old?.name} -> ${event.channel.name}"
    }

    @Subscribe
    fun left(event: MemberLeave) {
        seen += "left ${event.member?.nick}"
    }

    @Subscribe
    fun voice(event: VoiceStateUpdate) {
        seen += "voice ${event.oldChannelId} -> ${event.channelId}"
    }
}

private const val SERVER = """{
  "id": "1", "name": "Home", "owner_id": "10", "member_count": 3,
  "roles": [
    {"id": "1", "name": "@everyone", "permissions": "${1L shl 10 or (1L shl 11)}", "position": 0},
    {"id": "2", "name": "mod", "permissions": "${1L shl 13}", "position": 2},
    {"id": "3", "name": "helper", "permissions": "0", "position": 1}
  ],
  "channels": [
    {"id": "100", "name": "general", "type": 0, "position": 0, "permission_overwrites": [
      {"id": "1", "type": 0, "allow": "0", "deny": "${1L shl 11}"},
      {"id": "2", "type": 0, "allow": "${1L shl 11}", "deny": "0"}
    ]},
    {"id": "101", "name": "secret", "type": 0, "position": 1, "permission_overwrites": [
      {"id": "1", "type": 0, "allow": "0", "deny": "${1L shl 10}"}
    ]},
    {"id": "102", "name": "lounge", "type": 2, "position": 2}
  ],
  "threads": [{"id": "200", "name": "chat", "type": 11, "parent_id": "100"}],
  "members": [
    {"user": {"id": "10", "username": "owner"}, "roles": []},
    {"user": {"id": "11", "username": "mod"}, "roles": ["2"], "nick": "Moddy"},
    {"user": {"id": "12", "username": "new"}, "roles": ["3"]}
  ],
  "emojis": [{"id": "5", "name": "kiwi"}],
  "voice_states": [{"user_id": "11", "channel_id": "102"}]
}"""

class ParityTest {
    @Test
    fun `cache follows the gateway`() = kiwiTest<ParityBot> {
        seen.clear()
        dispatch("GUILD_CREATE", SERVER)
        val cache = bot.cache
        assertEquals("Home", cache.guild("1")?.name)
        assertEquals(listOf("general", "chat", "secret", "lounge"), cache.channels("1").map { it.name }.sortedBy {
            listOf("general", "chat", "secret", "lounge").indexOf(it)
        })
        assertEquals(listOf("mod", "helper", "@everyone"), cache.roles("1").map { it.name })
        assertEquals("Moddy", cache.member("1", "11")?.displayName)
        assertEquals(listOf("kiwi"), cache.emojis("1").map { it.name })
        assertEquals(listOf("11"), cache.voiceMembers("102").map { it.user.id })

        dispatch("CHANNEL_UPDATE", """{"id":"100","guild_id":"1","name":"lobby","type":0}""")
        dispatch("VOICE_STATE_UPDATE", """{"guild_id":"1","user_id":"11","channel_id":null}""")
        dispatch("GUILD_MEMBER_REMOVE", """{"guild_id":"1","user":{"id":"11","username":"mod"}}""")
        assertEquals(listOf("channel general -> lobby", "voice 102 -> null", "left Moddy"), seen)
        assertEquals("lobby", cache.channel("100")?.name)
        assertEquals(2, cache.guild("1")?.memberCount)
        assertNull(cache.member("1", "11"))
        assertTrue(cache.voiceMembers("102").isEmpty())

        dispatch("GUILD_DELETE", """{"id":"1"}""")
        assertNull(cache.guild("1"))
        assertNull(cache.channel("100"))
    }

    @Test
    fun `computes permissions`() = kiwiTest<ParityBot> {
        dispatch("GUILD_CREATE", SERVER)
        val cache = bot.cache
        fun can(user: String, channel: String?, permission: Permission) =
            permission in cache.permissions("1", user, channel)!!

        assertEquals(Permission.ALL, cache.permissions("1", "10", "101"))
        assertTrue(can("11", null, Permission.MANAGE_MESSAGES))
        assertTrue(can("12", null, Permission.SEND_MESSAGES))
        assertTrue(!can("12", "100", Permission.SEND_MESSAGES))
        assertTrue(can("11", "100", Permission.SEND_MESSAGES))
        assertTrue(!can("12", "200", Permission.SEND_MESSAGES))
        assertEquals(emptySet<Permission>(), cache.permissions("1", "11", "101"))
        assertNull(cache.permissions("1", "999"))
        assertTrue(cache.canModerate("1", "11", "12"))
        assertTrue(!cache.canModerate("1", "12", "11"))
        assertTrue(!cache.canModerate("1", "11", "10"))
    }

    @Test
    fun `reads every modal field`() = kiwiTest<ParityBot> {
        val modal = slash("form")
        assertEquals("survey", modal.modalId)
        val answer = submit(
            "survey", "colors" to listOf("red", "blue"), "size" to "l", "agree" to true, "shots" to listOf("a.png"),
        )
        assertEquals("red+blue l true a.png true", answer.content)
    }

    @Test
    fun `builds polls and emoji buttons`() = kiwiTest<ParityBot> {
        val poll = slash("poll").calls.single().body!!
        assertContains(poll, """"poll":{"question":{"text":"Lunch?"}""")
        assertContains(poll, """"duration":24,"allow_multiselect":true""")
        val button = slash("emoji").calls.single().body!!
        assertContains(button, """"emoji":{"name":"🚀"}""")
        assertTrue("\"label\"" !in button)
        assertEquals(Emoji("kiwi", "123"), Emoji.of("<:kiwi:123>"))
        assertEquals("<a:hi:9>", Emoji.of("<a:hi:9>").format)
    }

    @Test
    fun `registers translations and install types`() = kiwiTest<ParityBot> {
        val body = discord.calls.single { it.method == "PUT" }.body!!
        assertContains(body, """"name_localizations":{"ko":"고르기"}""")
        assertContains(body, """"description_localizations":{"ko":"보낼 곳"}""")
        assertContains(body, """"channel_types":[0,5]""")
        assertContains(body, """"integration_types":[0,1]""")
    }

    @Test
    fun `calls the server API`() = kiwiTest<ParityBot> {
        val client = bot.client
        client.setPermissions("100", "2", allow = setOf(Permission.SEND_MESSAGES), reason = "open")
        client.moveMember("1", "11", null)
        client.bulkBan("1", listOf("20", "21"))
        client.clearReactions("100", "7", "<:kiwi:123>")
        client.react("100", "7", "👍")
        client.editThread("200", archived = true)
        client.joinThread("200")
        client.moveChannel("1", "100", 2)
        client.crosspost("100", "7")
        client.deleteEmoji("1", "5")
        client.deleteApplicationEmoji("6")
        discord.stub("GET", "/audit-logs", """{"audit_log_entries":[{"id":"1","action_type":20,"reason":"spam"}]}""")
        assertEquals("spam", client.auditLog("1", action = 20).single().reason)
        discord.stub("GET", "/messages/pins", """{"items":[{"message":{"id":"7","channel_id":"100","content":"hi"}}]}""")
        assertEquals("hi", client.pins("100").single().content)
        discord.stub("POST", "/guilds/1/emojis", """{"id":"8","name":"new"}""")
        assertEquals("8", client.createEmoji("1", "new", byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)).id)

        val calls = discord.calls.map { "${it.method} ${it.path}" }
        assertTrue("PUT /channels/100/permissions/2" in calls)
        assertTrue("PATCH /guilds/1/members/11" in calls)
        assertTrue("POST /guilds/1/bulk-ban" in calls)
        assertTrue("DELETE /channels/100/messages/7/reactions/kiwi%3A123" in calls)
        assertTrue("PUT /channels/100/messages/7/reactions/%F0%9F%91%8D/@me" in calls)
        assertTrue("PATCH /channels/200" in calls)
        assertTrue("PUT /channels/200/thread-members/@me" in calls)
        assertTrue("PATCH /guilds/1/channels" in calls)
        assertTrue("POST /channels/100/messages/7/crosspost" in calls)
        assertTrue("DELETE /applications/1/emojis/6" in calls)
        assertTrue("GET /guilds/1/audit-logs?limit=50&action_type=20" in calls)
        assertContains(discord.calls.last().body!!, "data:image/png;base64,")
    }
}

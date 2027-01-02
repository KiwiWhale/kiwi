package openapi

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.RoleColors
import io.github.kiwiwhale.kiwi.discord.entity.ServerTag
import io.github.kiwiwhale.kiwi.discord.http.HttpCall
import io.github.kiwiwhale.kiwi.discord.http.HttpReply
import io.github.kiwiwhale.kiwi.discord.http.HttpTransport
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CopyOnWriteArrayList

class NewFieldsTest {
    private class Replies(private val body: (HttpCall) -> String) : HttpTransport {
        val calls = CopyOnWriteArrayList<HttpCall>()

        override suspend fun send(call: HttpCall): HttpReply {
            calls += call
            return HttpReply(200, body(call))
        }
    }

    private fun client(transport: HttpTransport) = DiscordClient(RestClient(transport))

    @Test
    fun permissionsComeFromDiscord(): Unit = runBlocking {
        val transport = Replies { """{"permissions":"${Permission.VIEW_CHANNEL.bit}"}""" }
        val client = client(transport)
        assertEquals(setOf(Permission.VIEW_CHANNEL), client.memberPermissions("1", "2"))
        assertEquals(setOf(Permission.VIEW_CHANNEL), client.rolePermissionsIn("3", "4", implicit = false))
        assertEquals("/guilds/1/permissions/member/2", transport.calls[0].path)
        assertEquals("/channels/3/permissions/role/4?implicit=false", transport.calls[1].path)
    }

    @Test
    fun inviteUsersAreSentAThousandAtATime(): Unit = runBlocking {
        val transport = Replies { "{}" }
        client(transport).addInviteUsers("abc", List(1500) { "$it" })
        assertEquals(2, transport.calls.size)
        assertEquals("/invites/abc/target-users/bulk-add", transport.calls[0].path)
    }

    @Test
    fun roleColorsAndServerTagAreRead(): Unit = runBlocking {
        val transport = Replies { call ->
            if ("/roles/" in call.path) {
                """{"id":"5","name":"mod","color":1,"colors":{"primary_color":1,"secondary_color":2,"tertiary_color":null}}"""
            } else {
                """{"id":"2","username":"mina","primary_guild":{"identity_guild_id":"9","identity_enabled":true,"tag":"KIWI"}}"""
            }
        }
        val client = client(transport)
        assertEquals(RoleColors(1, 2), client.role("1", "5").colors)
        assertEquals(ServerTag("9", "KIWI"), client.user("2").serverTag)
    }
}

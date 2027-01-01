package dashboardtest

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertContains
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.dashboard.WebDashboard
import io.github.kiwiwhale.kiwi.dashboard.annotation.Dashboard
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Range
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.settings.GuildSettings
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

@KiwiApplication
class DashboardBot

enum class Tone { CALM, LOUD }

@Dashboard("Welcome")
data class WelcomeSettings(
    val message: String = "hi <there>",
    val enabled: Boolean = true,
    @Range(1, 10) val limit: Int = 3,
    val tone: Tone = Tone.CALM,
    val words: List<String> = emptyList(),
)

@Component
class DashboardCommands(private val dashboard: WebDashboard) {
    @Command("dashboard")
    suspend fun open(context: CommandContext) = dashboard.open(context)
}

private val client = HttpClient.newHttpClient()

private fun send(url: String, body: Map<String, String>? = null, cookie: String? = null): HttpResponse<String> {
    val request = HttpRequest.newBuilder(URI(url))
    cookie?.let { request.header("Cookie", it) }
    body?.let { form ->
        val encoded = form.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, Charsets.UTF_8)}" }
        request.POST(HttpRequest.BodyPublishers.ofString(encoded))
    }
    return client.send(request.build(), HttpResponse.BodyHandlers.ofString())
}

class DashboardTest {
    private val configuration = mapOf("kiwi.dashboard.port" to "0")

    @Test
    fun onlyManagersGetALink() = kiwiTest<DashboardBot>(configuration) {
        val reply = slash("dashboard")
        assertContains(reply.content.orEmpty(), "Manage Server")
        assertTrue(reply.ephemeral)
    }

    @Test
    fun aLinkOpensOnceAndSaves() = kiwiTest<DashboardBot>(configuration) {
        val user = TestUser(permissions = setOf(Permission.MANAGE_GUILD))
        val reply = slash("dashboard", user = user)
        assertTrue(reply.ephemeral)
        val link = reply.content.orEmpty().substringAfter('<').substringBefore('>')
        val base = link.substringBefore("/login")
        val key = link.substringAfter("key=")

        assertEquals(403, send("$base/").statusCode())
        assertContains(send(link).body(), key)
        val login = send("$base/login", mapOf("key" to key))
        assertEquals(303, login.statusCode())
        val cookie = login.headers().firstValue("Set-Cookie").orElse("").substringBefore(';')
        assertEquals(403, send("$base/login", mapOf("key" to key)).statusCode())

        val page = send("$base/", cookie = cookie).body()
        assertContains(page, "hi &lt;there&gt;")
        val token = page.substringAfter("name=\"_token\" value=\"").substringBefore('"')
        val form = mapOf(
            "_token" to token, "_section" to "WelcomeSettings", "message" to "welcome",
            "limit" to "7", "tone" to "LOUD", "words" to "a, b",
        )
        assertEquals(403, send("$base/save", form + ("_token" to "wrong"), cookie).statusCode())
        assertEquals(400, send("$base/save", form + ("limit" to "11"), cookie).statusCode())
        assertEquals(303, send("$base/save", form, cookie).statusCode())
        val saved = component<GuildSettings>().get<WelcomeSettings>(user.guildId)
        assertEquals(WelcomeSettings("welcome", false, 7, Tone.LOUD, listOf("a", "b")).toString(), saved.toString())
    }
}

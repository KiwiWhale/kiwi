package components

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.entity.ImageFormat
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.message.Color
import io.github.kiwiwhale.kiwi.discord.message.ThumbnailSize
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.milliseconds

data class Theme(val accent: Color, val second: Color? = null)

@KiwiApplication
class ComponentsBot

@Component
class Actions {
    var picked: Theme? = null

    @Command("theme", "Pick colors")
    suspend fun theme(context: CommandContext) {
        picked = context.form<Theme>("Theme") ?: return
    }

    @Button("kick")
    suspend fun kick(context: ComponentContext) = context.reply("kicked")

    @Command("panel", "Show the menu")
    fun panel() = message {
        collapsible {
            item("Rules", expanded = true) {
                text("Be kind")
                row { overflow { group("Moderation") { item("kick", "Kick", danger = true) } } }
            }
        }
        section("Kiwi", thumbnail = "https://cdn.example/a.png", thumbnailSize = ThumbnailSize.SMALL)
    }
}

class ComponentsTest {
    @Test
    fun `a color field opens the picker and comes back`() = kiwiTest<ComponentsBot> {
        coroutineScope {
            val run = async { slash("theme") }
            withTimeout(5000.milliseconds) { while (discord.calls.none { ":modal" in it.body.orEmpty() }) delay(5.milliseconds) }
            val shown = discord.calls.first { ":modal" in it.body.orEmpty() }.body!!
            assertTrue("\"type\":28" in shown, shown)
            val id = Regex("kiwi:[^\"]*:modal").find(shown)!!.value
            submit(id, "accent" to Color.of("#9BD33F"))
            run.await()
        }
        assertEquals(Theme(Color(0x9BD33F)), component<Actions>().picked)
    }

    @Test
    fun `an item of an overflow menu is a button`() = kiwiTest<ComponentsBot> {
        slash("panel")
        assertEquals("kicked", pick("kick").content)
    }

    @Test
    fun `refuses what Discord would`() {
        assertFailsWith<KiwiException> { message { row { overflow {} } } }
        assertFailsWith<KiwiException> { message { collapsible {} } }
        assertFailsWith<KiwiException> {
            message { collapsible { item("a") { collapsible { item("b") { text("c") } } } } }
        }
        assertFailsWith<KiwiException> {
            message { content = "x"; row { overflow { item("a", "A") } } }
        }
    }

    @Test
    fun `asks for other image formats`() {
        val user = User("1", "kiwi", avatar = "a_abc")
        assertTrue(user.avatarUrl(64).endsWith("a_abc.gif?size=64"))
        assertTrue(user.avatarUrl(ImageFormat.AVIF, 64).endsWith("a_abc.avif?size=64&animated=true"))
    }
}

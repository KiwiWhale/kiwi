package panels

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.annotation.Panel
import io.github.kiwiwhale.kiwi.discord.panel.PanelContext
import io.github.kiwiwhale.kiwi.discord.panel.Panels
import io.github.kiwiwhale.kiwi.test.KiwiTestBot
import io.github.kiwiwhale.kiwi.test.kiwiTest

@KiwiApplication
class PanelBot

@Component
class Board {
    var count = 0

    @Panel("status")
    fun status(context: PanelContext) = "Count $count in ${context.guildId}"
}

class PanelTest {
    private fun bot(block: suspend KiwiTestBot.() -> Unit) = kiwiTest<PanelBot> {
        discord.stub("GET", "/channels/300", """{"id":"300","guild_id":"10","type":0,"name":"general"}""")
        block()
    }

    private fun KiwiTestBot.calls(method: String) =
        discord.calls.filter { it.method == method && "/messages" in it.path }

    @Test
    fun postsThenEditsOnlyWhatChanged() = bot {
        val panels = component<Panels>()
        panels.show("status", "300")
        assertTrue("Count 0 in 10" in calls("POST").single().body!!)
        assertEquals(listOf("300").toString(), panels.channels("status").toString())

        panels.refresh("status")
        assertEquals(0, calls("PATCH").size)

        component<Board>().count = 1
        panels.refresh("status")
        assertTrue("Count 1 in 10" in calls("PATCH").single().body!!)
    }

    @Test
    fun forgetsADeletedMessage() = bot {
        val panels = component<Panels>()
        panels.show("status", "300")
        discord.stub("PATCH", "/channels/300/messages/900", """{"message":"Unknown Message","code":10008}""", 404)
        component<Board>().count = 2
        panels.refresh("status")
        assertTrue(panels.channels("status").isEmpty())
    }

    @Test
    fun showingAgainReplacesIt() = bot {
        val panels = component<Panels>()
        panels.show("status", "300")
        panels.show("status", "300")
        assertEquals(2, calls("POST").size)
        assertEquals("/channels/300/messages/900", calls("DELETE").single().path)
        assertTrue(panels.remove("status", "300"))
        assertTrue(!panels.remove("status", "300"))
    }
}

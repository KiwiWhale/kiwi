package preflighttest

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.bot.missingSwitches
import io.github.kiwiwhale.kiwi.discord.entity.Intent

class PreflightTest {
    private val wanted = setOf(Intent.GUILDS, Intent.GUILD_MEMBERS, Intent.MESSAGE_CONTENT)

    @Test
    fun namesEveryMissingSwitch() {
        val message = missingSwitches("42", 0, wanted)!!
        assertTrue("Server Members Intent" in message && "Message Content Intent" in message)
        assertTrue("applications/42/bot" in message)
    }

    @Test
    fun acceptsTheSwitchesOfSmallAndVerifiedBots() {
        assertEquals(null, missingSwitches("42", (1 shl 15) or (1 shl 18), wanted))
        assertEquals(null, missingSwitches("42", 0, setOf(Intent.GUILDS)))
    }
}

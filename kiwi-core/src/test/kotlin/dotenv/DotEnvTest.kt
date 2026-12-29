package dotenv

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.config.Configuration
import java.io.File

class DotEnvTest {
    @Test
    fun readsNamesAndValues() {
        val file = File.createTempFile("kiwi", ".env")
        file.writeText(
            "\uFEFF# secrets\nDISCORD_TOKEN=abc.def # mine\nexport A=1\nB=\"two # words\"\n" +
                "C='x=y'\nEMPTY=\nnot a line\n",
        )
        val values = Configuration.readDotEnv(file)
        file.delete()
        assertEquals(values, mapOf("DISCORD_TOKEN" to "abc.def", "A" to "1", "B" to "two # words", "C" to "x=y"))
        assertEquals("abc.def", Configuration(environment = values)["discord.token"])
    }

    @Test
    fun saysWhereToPutAMissingValue() {
        val error = assertFailsWith<KiwiException> { Configuration().require("discord.token") }
        assertTrue("DISCORD_TOKEN=... to a .env file" in error.message.orEmpty())
    }
}

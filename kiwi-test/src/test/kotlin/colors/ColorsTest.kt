package colors

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.discord.message.Colors

class ColorsTest {
    @Test
    fun readsHexAndRgb() {
        assertEquals(Colors.KIWI, Colors.hex("#9BD33F"))
        assertEquals(Colors.KIWI, Colors.hex("9bd33f"))
        assertEquals(0xFFCC00, Colors.hex("#FC0"))
        assertEquals(Colors.KIWI, Colors.rgb(155, 211, 63))
        for (wrong in listOf("", "#12", "#GGGGGG", "+12345", "-12")) {
            assertFailsWith<KiwiException> { Colors.hex(wrong) }
        }
        assertFailsWith<KiwiException> { Colors.rgb(256, 0, 0) }
    }
}

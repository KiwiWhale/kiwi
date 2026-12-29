package io.github.kiwiwhale.kiwi

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertContains
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.check.assertNull
import io.github.kiwiwhale.kiwi.scheduling.CronExpression
import java.time.ZonedDateTime

class CronTest {
    private fun next(cron: String, after: String) =
        CronExpression(cron).next(ZonedDateTime.parse(after))?.toString()

    private fun seoul(time: String) = "$time+09:00[Asia/Seoul]"

    @Test
    fun `skips the weekend`() {
        assertEquals(seoul("2026-12-28T09:00"), next("0 9 * * MON-FRI", seoul("2026-12-25T10:00")))
    }

    @Test
    fun `steps through minutes and seconds`() {
        assertEquals(seoul("2026-12-27T10:15"), next("*/15 * * * *", seoul("2026-12-27T10:07:30")))
        assertEquals(seoul("2026-12-27T10:02:30"), next("30 */2 * * * *", seoul("2026-12-27T10:01")))
    }

    @Test
    fun `is strictly after the given time`() {
        assertEquals(seoul("2026-12-28T00:00"), next("0 0 * * *", seoul("2026-12-27T00:00")))
    }

    @Test
    fun `finds leap days and gives up on impossible dates`() {
        assertEquals(seoul("2028-02-29T00:00"), next("0 0 29 2 *", seoul("2026-12-27T00:00")))
        assertNull(next("0 0 31 FEB *", seoul("2026-12-27T00:00")))
    }

    @Test
    fun `a restricted day or weekday is enough`() {
        assertEquals(seoul("2026-12-04T00:00"), next("0 0 13 * FRI", seoul("2026-12-01T00:00")))
        assertEquals(seoul("2026-12-27T00:00"), next("0 0 * * 7", seoul("2026-12-26T00:00")))
    }

    @Test
    fun `clocks going back`() {
        val first = "2026-11-01T01:30-04:00[America/New_York]"
        assertEquals("2026-11-02T01:30-05:00[America/New_York]", next("30 1 * * *", first))
        assertEquals("2026-11-01T01:30-05:00[America/New_York]", next("30 * * * *", first))
    }

    @Test
    fun `explains a bad expression`() {
        assertContains(assertFailsWith<KiwiException> { CronExpression("61 * * * *") }.message!!, "outside 0-59")
        assertContains(assertFailsWith<KiwiException> { CronExpression("* * *") }.message!!, "5 fields")
    }
}

package io.github.kiwiwhale.kiwi

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertContains
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.log.LogFormatter
import io.github.kiwiwhale.kiwi.log.banner
import java.util.logging.Level
import java.util.logging.LogRecord

class ConsoleTest {
    @Test
    fun `log levels stay English on any system language`() {
        val record = LogRecord(Level.INFO, "hello").apply { loggerName = "test" }
        val before = java.util.Locale.getDefault()
        java.util.Locale.setDefault(java.util.Locale.KOREA)
        try {
            assertContains(LogFormatter(color = false).format(record), "INFO  test - hello")
        } finally {
            java.util.Locale.setDefault(before)
        }
    }

    @Test
    fun `banner spells KIWI without slashes`() {
        val banner = banner(color = false, Charsets.UTF_8, version = "1.2.3", java = 25)
        assertTrue('/' !in banner && '\\' !in banner)
        assertContains(banner, "v1.2.3 · Java 25")
        assertContains(banner(color = false, Charsets.US_ASCII), "KIWI")
    }
}

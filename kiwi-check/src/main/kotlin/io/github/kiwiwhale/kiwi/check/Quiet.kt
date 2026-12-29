package io.github.kiwiwhale.kiwi.check

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.logging.Handler
import java.util.logging.LogRecord
import java.util.logging.Logger
import java.util.logging.SimpleFormatter

/** Keeps log lines to itself while [during] runs, and hands them over only if it fails. */
object Quiet {
    private val kept = ConcurrentLinkedQueue<String>()
    private val root = Logger.getLogger("")
    private var printers = emptyArray<Handler>()
    private var running = 0

    private val keeper = object : Handler() {
        private val time = DateTimeFormatter.ofPattern("HH:mm:ss")
        private val text = SimpleFormatter()

        override fun publish(record: LogRecord) {
            val trace = record.thrown?.let { "\n" + it.stackTraceToString().trimEnd() }.orEmpty()
            // `Level.name` stays English whatever the system language is.
            kept.add("${time.format(LocalTime.now())} ${record.level.name} ${record.loggerName} - ${text.formatMessage(record)}$trace")
        }

        override fun flush() = Unit

        override fun close() = Unit
    }

    fun <T> during(onFailure: (lines: List<String>) -> Unit = { it.forEach(::println) }, block: () -> T): T {
        // Inside another one, the outer keeps the lines.
        val outer = start()
        try {
            return block()
        } catch (e: Throwable) {
            if (outer) onFailure(kept.toList())
            throw e
        } finally {
            stop()
        }
    }

    // Tests may run side by side, so only the first takes the printers away and the last gives them back.
    @Synchronized
    private fun start(): Boolean {
        if (running++ > 0) return false
        printers = root.handlers
        printers.forEach(root::removeHandler)
        root.addHandler(keeper)
        return true
    }

    @Synchronized
    private fun stop() {
        if (--running > 0) return
        root.removeHandler(keeper)
        printers.forEach(root::addHandler)
        kept.clear()
    }
}

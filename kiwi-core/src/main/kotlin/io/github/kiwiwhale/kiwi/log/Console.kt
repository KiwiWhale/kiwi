package io.github.kiwiwhale.kiwi.log

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.config.Configuration
import java.nio.charset.Charset
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.logging.*

private const val RESET = "\u001B[0m"

private const val GREEN = "\u001B[38;5;149m"

private const val GRAY = "\u001B[90m"

private const val YELLOW = "\u001B[33m"

private const val RED = "\u001B[31m"

private val art = listOf(
    "██   ██   ██████   ██      ██   ██████",
    "██  ██      ██     ██      ██     ██",
    "█████       ██     ██  ██  ██     ██",
    "██  ██      ██     ██ ████ ██     ██",
    "██   ██   ██████    ███  ███    ██████",
)

internal fun colorsSupported(environment: Map<String, String> = System.getenv()): Boolean =
    "NO_COLOR" !in environment && environment["TERM"].let { it != null && it != "dumb" }

internal fun banner(color: Boolean, charset: Charset, version: String? = null, java: Int = Runtime.version().feature()): String {
    // Some Windows code pages lack the block character.
    val lines = if (art.all(charset.newEncoder()::canEncode)) art else listOf("KIWI")
    val [green, gray, end] = if (color) Triple(GREEN, GRAY, RESET) else Triple("", "", "")
    val logo = lines.joinToString("\n") { "  $green$it$end" }
    val details = listOfNotNull(version?.let { "v$it" }, "Java $java").joinToString(" · ")
    return "\n$logo\n\n  Discord bots, made simple.   $gray$details$end\n"
}

/** Level names stay English whatever the system language is. */
internal class LogFormatter(private val color: Boolean) : Formatter() {
    private val time = DateTimeFormatter.ofPattern("HH:mm:ss")

    override fun format(record: LogRecord): String {
        val [level, tint] = when {
            record.level.intValue() >= Level.SEVERE.intValue() -> "ERROR" to RED
            record.level.intValue() >= Level.WARNING.intValue() -> "WARN " to YELLOW
            record.level.intValue() >= Level.INFO.intValue() -> "INFO " to GREEN
            else -> "DEBUG" to GRAY
        }
        val now = time.format(LocalTime.now())
        val prefix = if (color) "$GRAY$now$RESET $tint$level$RESET ${GRAY}${record.loggerName}$RESET"
        else "$now $level ${record.loggerName}"
        val trace = record.thrown?.let { "\n" + it.stackTraceToString().trimEnd() }.orEmpty()
        // Clears what was on the line before, such as the end of Gradle's progress bar.
        val clear = if (color) "\u001B[K" else ""
        return "$prefix - ${formatMessage(record)}$trace$clear\n"
    }
}

private class StandardOutput(color: Boolean) : Handler() {
    init {
        formatter = LogFormatter(color)
    }

    override fun publish(record: LogRecord) {
        if (isLoggable(record)) print(formatter.format(record))
    }

    override fun flush() = System.out.flush()

    override fun close() = flush()
}

/** Replaces the JDK's default console output, unless the application configured logging itself. */
internal fun useKiwiLogFormat() {
    val custom = listOf("config.file", "config.class", "SimpleFormatter.format")
    if (custom.any { System.getProperty("java.util.logging.$it") != null }) return
    val root = Logger.getLogger("")
    val console = root.handlers.filterIsInstance<ConsoleHandler>()
    if (console.isEmpty()) return
    console.forEach(root::removeHandler)
    root.addHandler(StandardOutput(colorsSupported()))
}

internal fun printBanner() {
    if (Configuration.load()["kiwi.banner"] == "false") return
    val name = System.getProperty("stdout.encoding")
    val charset = if (name == null) Charset.defaultCharset() else Charset.forName(name)
    // Read from the jar, so it is absent when running from class directories.
    val version = Application::class.java.`package`?.implementationVersion
    println(banner(colorsSupported(), charset, version))
}

// Held here, because the JDK forgets the level of a logger nobody keeps.
private val kiwiLogger = Logger.getLogger("kiwi")

/** Turns on kiwi's own debug lines, under every logger named `kiwi`. */
internal fun useDebugLog(enabled: Boolean) {
    kiwiLogger.level = if (enabled) Level.FINE else null
}

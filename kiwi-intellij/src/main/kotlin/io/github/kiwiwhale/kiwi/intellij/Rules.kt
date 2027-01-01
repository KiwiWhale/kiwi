package io.github.kiwiwhale.kiwi.intellij

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

// Nothing here needs the IDE. It mirrors the checks kiwi makes when the bot starts.

private val NAME = Regex("[-_'\\p{L}\\p{N}]{1,32}")
private val PLACEHOLDER = Regex("\\{[A-Za-z_][A-Za-z0-9_]*}")

/** Why Discord would refuse a slash command called [name], or null when it is fine. */
fun commandNameProblem(name: String): String? {
    val parts = name.split(' ')
    return when {
        parts.size > 3 -> "A command has at most three levels"
        parts.any { !NAME.matches(it) } -> "Each word takes 1 to 32 letters, digits, - or _"
        parts.any { it != it.lowercase() } -> "Command names are lower case"
        else -> null
    }
}

fun descriptionProblem(description: String): String? =
    if (description.length in 1..100) null else "A description takes 1 to 100 characters, not ${description.length}"

/** Whether a custom id such as "kick:2" is answered by a pattern such as "kick:{target}". */
fun idMatches(pattern: String, id: String): Boolean =
    Regex(pattern.split(PLACEHOLDER).joinToString("([^:]*)") { if (it.isEmpty()) "" else Regex.escape(it) })
        .matches(id)

/** `discord.devGuild` is also read from `DISCORD_DEV_GUILD`. */
fun environmentName(key: String): String =
    key.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").replace('.', '_').replace('-', '_').uppercase()

/** The keys kiwi and its modules read. */
val KIWI_KEYS: List<String> = listOf(
    "discord.token", "discord.devGuild", "discord.prefix", "discord.owners", "discord.errorChannel",
    "discord.workers", "discord.shards", "discord.shardIds", "discord.leaveWhenAlone", "discord.aloneAfter",
    "kiwi.profile", "kiwi.language", "kiwi.banner", "kiwi.debug", "kiwi.devtools", "kiwi.instance", "kiwi.store",
    "kiwi.metrics.port", "kiwi.metrics.host",
    "kiwi.lavalink.url", "kiwi.lavalink.password", "kiwi.lavalink.restore", "kiwi.voice.libdave",
    "database.url", "database.type", "database.host", "database.port", "database.name", "database.user",
    "database.password", "database.poolSize", "database.createTables",
)

/** Why `@Every` would not start with [text], or null when it is fine. */
fun intervalProblem(text: String, allowZero: Boolean = false): String? {
    val duration = Duration.parseOrNull(text) ?: return "Not a duration, such as 30s, 5m or 1h"
    return if (duration.isPositive() || allowZero && duration == Duration.ZERO) null else "The interval must be positive"
}

/** Why `@Timeout` would not start with [text], or null when it is fine. */
fun timeoutProblem(text: String): String? =
    if (Duration.parseOrNull(text)?.isPositive() == true) null else "Write a time, such as 10s or 2m"

/** Why `@Panel(every = ...)` would not start with [text]. Empty draws the panel once. */
fun panelProblem(text: String): String? {
    if (text.isEmpty()) return null
    val every = Duration.parseOrNull(text) ?: return "Not a duration, such as 30s or 5m"
    return if (every >= 5.seconds) null else "A panel is redrawn every 5s at most"
}

/** The option name kiwi gives a parameter: `userName` is `user_name`. */
fun optionName(parameter: String): String = parameter.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").lowercase()

private val MONTHS = "JAN FEB MAR APR MAY JUN JUL AUG SEP OCT NOV DEC".split(' ')
private val WEEKDAYS = "SUN MON TUE WED THU FRI SAT".split(' ')

/** The checks of kiwi's cron parser: 5 fields, or 6 with seconds first. */
fun cronProblem(expression: String): String? {
    val fields = expression.trim().split(Regex("\\s+")).toMutableList()
    if (fields.size == 5) fields.add(0, "0")
    if (fields.size != 6) return "A schedule needs 5 fields, or 6 with seconds"
    val limits = listOf(0..59, 0..59, 0..23, 1..31, 1..12, 0..7)
    return fields.indices.firstNotNullOfOrNull { index ->
        val names = when (index) {
            4 -> MONTHS
            5 -> WEEKDAYS
            else -> emptyList()
        }
        fieldProblem(fields[index], limits[index], names, if (index == 4) 1 else 0)
    }
}

private fun fieldProblem(field: String, limit: IntRange, names: List<String>, first: Int): String? {
    for (part in field.split(',')) {
        val pieces = part.split('/')
        if (pieces.size > 2) return "Too many '/' in '$part'"
        val step = pieces.getOrNull(1)
        if (step != null && (step.toIntOrNull() ?: 0) <= 0) return "Bad step '$step'"
        val range = pieces[0]
        if (range == "*" || range == "?") continue
        val ends = if ('-' in range) listOf(range.substringBefore('-'), range.substringAfter('-')) else listOf(range)
        val numbers = ends.map { text ->
            val named = names.indexOf(text.uppercase())
            val value = if (named >= 0) named + first else text.toIntOrNull() ?: return "'$text' is not a number"
            if (value !in limit) return "$value is outside ${limit.first}-${limit.last}"
            value
        }
        if (numbers.first() > numbers.last()) return "The range '$range' goes backwards"
    }
    return null
}

/** Two handlers with the same key stop the bot. Text commands ignore case. */
fun claimKey(annotation: String, value: String): String =
    "$annotation ${if (annotation == "TextCommand") value.lowercase() else value}"

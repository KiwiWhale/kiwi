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

/** The keys kiwi and its modules read, each with what it is for. */
val KIWI_KEY_HELP: Map<String, String> = linkedMapOf(
    "discord.token" to "Bot token. Keep it out of git",
    "discord.devGuild" to "Server that gets commands at once",
    "discord.prefix" to "What chat commands start with",
    "discord.owners" to "User ids for @OwnerOnly",
    "discord.errorChannel" to "Channel that gets logged errors",
    "discord.workers" to "Tokens of extra voice bots",
    "discord.shards" to "Total shards, 0 asks Discord",
    "discord.shardIds" to "Shards of this process",
    "discord.leaveWhenAlone" to "Leave an empty voice channel",
    "discord.aloneAfter" to "How long alone before that",
    "discord.etf" to "Binary gateway encoding",
    "kiwi.profile" to "Which @Profile classes run",
    "kiwi.language" to "Default language",
    "kiwi.banner" to "Show the banner at startup",
    "kiwi.debug" to "Log more",
    "kiwi.devtools" to "Restart on changes",
    "kiwi.instance" to "Name of this process for @Task",
    "kiwi.store" to "Store file, or database",
    "kiwi.leases" to "database keeps cooldowns",
    "kiwi.metrics.port" to "Serves /health and /metrics",
    "kiwi.metrics.host" to "Where metrics listen",
    "kiwi.dashboard.port" to "Serves the web dashboard",
    "kiwi.dashboard.host" to "Where the dashboard listens",
    "kiwi.dashboard.url" to "Public address of the dashboard",
    "kiwi.lavalink.url" to "Lavalink server",
    "kiwi.lavalink.password" to "Lavalink password",
    "kiwi.lavalink.restore" to "Play on after a restart",
    "kiwi.voice.libdave" to "Path of the libdave library",
    "database.url" to "JDBC address",
    "database.type" to "Database kind",
    "database.host" to "Database host",
    "database.port" to "Database port",
    "database.name" to "Database name",
    "database.user" to "Database user",
    "database.password" to "Database password",
    "database.poolSize" to "Most connections",
    "database.createTables" to "Create missing tables",
)

val KIWI_KEYS: List<String> = KIWI_KEY_HELP.keys.toList()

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

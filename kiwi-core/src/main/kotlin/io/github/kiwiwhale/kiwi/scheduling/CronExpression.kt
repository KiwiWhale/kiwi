package io.github.kiwiwhale.kiwi.scheduling

import io.github.kiwiwhale.kiwi.KiwiException
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * A cron schedule: `minute hour day month weekday`, with an optional leading seconds field.
 * Supports `*`, lists, ranges, steps and names such as MON or JAN.
 */
class CronExpression(val expression: String) {
    private val seconds: Set<Int>
    private val minutes: Set<Int>
    private val hours: Set<Int>
    private val days: Set<Int>
    private val months: Set<Int>
    private val weekdays: Set<Int>
    private val anyDay: Boolean
    private val anyWeekday: Boolean

    init {
        val fields = expression.trim().split(Regex("\\s+")).toMutableList()
        if (fields.size == 5) fields.add(0, "0")
        if (fields.size != 6) fail("needs 5 fields, or 6 with seconds")
        seconds = parse(fields[0], 0, 59)
        minutes = parse(fields[1], 0, 59)
        hours = parse(fields[2], 0, 23)
        days = parse(fields[3], 1, 31)
        months = parse(fields[4], 1, 12, MONTHS, 1)
        weekdays = parse(fields[5], 0, 7, WEEKDAYS, 0).map { it % 7 }.toSet()
        anyDay = fields[3] == "*" || fields[3] == "?"
        anyWeekday = fields[5] == "*" || fields[5] == "?"
    }

    /** The first time strictly after [after], or null if the date never happens. */
    fun next(after: ZonedDateTime): ZonedDateTime? {
        val found = search(after.toLocalDateTime(), after)
        if (hours.size != 24) return found
        // When clocks go back, hourly jobs run through both hours and daily ones run once.
        val change = after.zone.rules.getTransition(after.toLocalDateTime())
        if (change == null || !change.isOverlap || after.offset != change.offsetBefore) return found
        val repeated = search(change.dateTimeAfter.minusSeconds(1), after)
        return listOfNotNull(found, repeated).minByOrNull { it.toInstant() }
    }

    private fun search(from: LocalDateTime, after: ZonedDateTime): ZonedDateTime? {
        var time = from.truncatedTo(ChronoUnit.SECONDS).plusSeconds(1)
        // Far enough to reach the next 29 February from anywhere.
        val limit = time.plusYears(9)
        while (time.isBefore(limit)) {
            time = when {
                time.monthValue !in months -> time.toLocalDate().withDayOfMonth(1).plusMonths(1).atStartOfDay()
                !matchesDay(time) -> time.toLocalDate().plusDays(1).atStartOfDay()
                time.hour !in hours -> time.truncatedTo(ChronoUnit.HOURS).plusHours(1)
                time.minute !in minutes -> time.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
                time.second !in seconds -> time.plusSeconds(1)
                else -> {
                    var found = time.atZone(after.zone)
                    if (!found.isAfter(after) && hours.size == 24) found = found.withLaterOffsetAtOverlap()
                    if (found.isAfter(after)) return found
                    time.plusSeconds(1)
                }
            }
        }
        return null
    }

    // As in cron, a restricted day and a restricted weekday match either one.
    private fun matchesDay(time: LocalDateTime): Boolean {
        val day = time.dayOfMonth in days
        val weekday = time.dayOfWeek.value % 7 in weekdays
        return if (anyDay || anyWeekday) day && weekday else day || weekday
    }

    private fun parse(field: String, min: Int, max: Int, names: List<String> = emptyList(), first: Int = 0): Set<Int> {
        fun number(text: String): Int {
            val named = names.indexOf(text.uppercase())
            val value = if (named >= 0) named + first else text.toIntOrNull() ?: fail("'$text' is not a number")
            if (value !in min..max) fail("$value is outside $min-$max")
            return value
        }
        return field.split(',').flatMap { part ->
            val pieces = part.split('/')
            if (pieces.size > 2) fail("too many '/' in '$part'")
            val step = pieces.getOrNull(1)?.let { it.toIntOrNull()?.takeIf { n -> n > 0 } ?: fail("bad step '$it'") }
            val range = pieces[0]
            val bounds = when {
                range == "*" || range == "?" -> min..max
                '-' in range -> number(range.substringBefore('-'))..number(range.substringAfter('-'))
                else -> number(range).let { it..(if (step == null) it else max) }
            }
            if (bounds.isEmpty()) fail("'$range' runs backwards")
            bounds step (step ?: 1)
        }.toSet()
    }

    private fun fail(reason: String): Nothing = throw KiwiException("Invalid cron '$expression': $reason")

    override fun toString() = expression

    private companion object {
        val MONTHS = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
        val WEEKDAYS = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
    }
}

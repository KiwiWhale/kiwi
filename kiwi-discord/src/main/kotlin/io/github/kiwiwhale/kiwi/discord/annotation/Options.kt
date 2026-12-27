package io.github.kiwiwhale.kiwi.discord.annotation

import io.github.kiwiwhale.kiwi.discord.entity.ChannelType

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Option(val description: String = "", val name: String = "")

/**
 * The name and description shown to users of another language, on a command or one of its options.
 * [locale] is a Discord locale such as "ko" or "ja". For subcommands, [name] renames the last word.
 */
@Repeatable
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.VALUE_PARAMETER)
annotation class Localized(val locale: String, val name: String = "", val description: String = "")

/** Limits which channels a Channel option offers. */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class ChannelTypes(vararg val value: ChannelType)

/** Bounds for a number option. */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Range(val min: Long = Long.MIN_VALUE, val max: Long = Long.MAX_VALUE)

/** Length limits for a String option. */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Length(val min: Int = 0, val max: Int = 6000)

/** The values a user can pick for a String option. */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Choices(vararg val value: String)

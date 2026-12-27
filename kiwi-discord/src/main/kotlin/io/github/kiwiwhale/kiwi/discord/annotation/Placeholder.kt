package io.github.kiwiwhale.kiwi.discord.annotation

/** The grey text shown in an empty input of a form. Without it kiwi writes one from the label. */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Placeholder(val text: String)

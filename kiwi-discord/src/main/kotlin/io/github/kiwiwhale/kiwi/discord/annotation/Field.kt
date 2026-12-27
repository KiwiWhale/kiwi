package io.github.kiwiwhale.kiwi.discord.annotation

/**
 * How a property of a form class is shown. Without it the label comes from the property's name.
 * [long] gives a text area.
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Field(
    val label: String = "",
    val placeholder: String = "",
    val description: String = "",
    val long: Boolean = false,
)

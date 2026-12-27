package io.github.kiwiwhale.kiwi.discord.annotation

import io.github.kiwiwhale.kiwi.annotation.HandlerAnnotation

/**
 * A message that kiwi posts once and then keeps up to date, through
 * [io.github.kiwiwhale.kiwi.discord.panel.Panels]. The function returns a String, an Embed or a message,
 * and may take a `PanelContext`. [every] is how often it is drawn again, such as "1m";
 * without it only `Panels.refresh` does that.
 */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Panel(val name: String, val every: String = "")

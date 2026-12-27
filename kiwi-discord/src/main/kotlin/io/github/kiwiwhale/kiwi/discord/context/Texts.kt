package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.variable.Viewer
import kotlin.reflect.KClass

private fun CallContext.viewer() = Viewer(user, member, guildId)

/** [text] with `{name}`, `{server}` and your `@Variable` values filled in for this user. */
suspend fun CallContext.fill(text: String): String = client.variables.fill(text, viewer(), emptyMap())

/** A text from the lang files like [CallContext.t], with `@Variable` values filled in as well. */
suspend fun CallContext.translate(key: String, vararg values: Pair<String, Any?>): String {
    val locale = (this as? InteractionContext)?.interaction?.json?.stringOrNull("locale")
    val text = client.translations.find(key, locale) ?: return t(key)
    return client.variables.fill(text, viewer(), values.toMap())
}

/** Drops what `@Remember` saved of [T] for this user. */
inline fun <reified T : Any> CallContext.forgetForm() = forgetForm(T::class)

fun CallContext.forgetForm(type: KClass<*>) = client.store.remove(rememberKey(type, user.id))

internal fun rememberKey(type: KClass<*>, userId: String) = "kiwi.form.${type.qualifiedName}.$userId"

package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.i18n.Translations

class AutocompleteContext internal constructor(
    val user: User,
    val guildId: String?,
    val input: String,
    private val values: Map<String, String>,
    val locale: String?,
    private val translations: Translations,
) {
    fun t(key: String, vararg values: Pair<String, Any?>): String = translations.get(key, locale, *values)

    /** Another option the user has already filled in. */
    fun option(name: String): String? = values[name]
}

data class Choice(val name: String, val value: String = name)

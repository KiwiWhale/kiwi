package io.github.kiwiwhale.kiwi.i18n

import io.github.kiwiwhale.kiwi.log.Log
import java.io.File
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Texts from `lang/{language}.properties`, on the classpath or in ./lang.
 * A locale such as `en-GB` falls back to `en`, then to [defaultLanguage].
 */
class Translations(
    private val loader: ClassLoader,
    private val defaultLanguage: String = "en",
    private val directory: File = File("lang"),
) {
    private val log = Log("kiwi.lang")
    private val bundles = ConcurrentHashMap<String, Map<String, String>>()
    private val missing = ConcurrentHashMap.newKeySet<String>()

    /** The text for [key] with each `{name}` filled in, or the key itself if no file has it. */
    fun get(key: String, locale: String? = null, vararg values: Pair<String, Any?>): String =
        find(key, locale, *values) ?: key.also { if (missing.add(key)) log.warn("No translation for '$key'") }

    fun find(key: String, locale: String? = null, vararg values: Pair<String, Any?>): String? {
        val wanted = listOfNotNull(locale, defaultLanguage).flatMap { listOf(it, it.substringBefore('-')) }
        val text = wanted.firstNotNullOfOrNull { bundle(it)[key] } ?: return null
        if (values.isEmpty()) return text
        val named = values.toMap()
        return PLACEHOLDER.replace(text) {
            val name = it.groupValues[1]
            if (name in named) named[name].toString() else it.value
        }
    }

    private fun bundle(language: String): Map<String, String> = bundles.getOrPut(language) {
        // The value comes from outside, so it must not reach other files.
        if (!LANGUAGE.matches(language)) return@getOrPut emptyMap()
        val properties = Properties()
        val name = "$language.properties"
        // Every jar may bring its own file. Loading backwards lets the first on the classpath win.
        loader.getResources("lang/$name").toList().asReversed().forEach { url ->
            url.openStream().reader(Charsets.UTF_8).use(properties::load)
        }
        File(directory, name).takeIf { it.isFile }?.reader(Charsets.UTF_8)?.use(properties::load)
        properties.stringPropertyNames().associateWith { properties.getProperty(it) }
    }

    private companion object {
        val LANGUAGE = Regex("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,4})?")
        val PLACEHOLDER = Regex("\\{(\\w+)}")
    }
}

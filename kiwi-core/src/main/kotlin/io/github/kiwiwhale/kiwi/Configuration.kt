package io.github.kiwiwhale.kiwi

import java.io.File
import java.util.Properties
import kotlin.reflect.KClass
import kotlin.reflect.full.primaryConstructor

/** Priority: environment variables, then ./kiwi.properties, then classpath kiwi.properties. */
class Configuration(
    private val values: Map<String, String> = emptyMap(),
    private val environment: Map<String, String> = emptyMap(),
) {
    operator fun get(key: String): String? = environment[environmentName(key)] ?: values[key]

    fun require(key: String): String =
        get(key) ?: throw KiwiException("Missing configuration '$key' (env: ${environmentName(key)})")

    fun <T : Any> bind(type: KClass<T>, prefix: String): T {
        val constructor = type.primaryConstructor
            ?: throw KiwiException("${type.simpleName} needs a primary constructor")
        val arguments = constructor.parameters.mapNotNull { parameter ->
            val key = "$prefix.${parameter.name}"
            val raw = get(key)
            when {
                raw != null -> parameter to convertValue(raw, parameter.type)
                parameter.isOptional -> null
                parameter.type.isMarkedNullable -> parameter to null
                else -> throw KiwiException("Missing configuration '$key' (env: ${environmentName(key)})")
            }
        }.toMap()
        return constructor.callBy(arguments)
    }

    companion object {
        fun load(loader: ClassLoader = Thread.currentThread().contextClassLoader): Configuration {
            val properties = Properties()
            loader.getResourceAsStream("kiwi.properties")?.reader(Charsets.UTF_8)?.use(properties::load)
            File("kiwi.properties").takeIf { it.isFile }?.reader(Charsets.UTF_8)?.use(properties::load)
            val values = properties.stringPropertyNames().associateWith { properties.getProperty(it) }
            return Configuration(values, System.getenv())
        }

        fun environmentName(key: String): String =
            key.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").replace('.', '_').replace('-', '_').uppercase()
    }
}

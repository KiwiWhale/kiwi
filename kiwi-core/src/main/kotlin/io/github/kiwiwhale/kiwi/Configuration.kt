package io.github.kiwiwhale.kiwi

import java.io.File
import java.util.Properties
import kotlin.reflect.KClass
import kotlin.reflect.full.primaryConstructor

/**
 * Priority: environment variables, then ./kiwi.properties, then classpath kiwi.properties.
 * With `kiwi.profile=dev`, `kiwi-dev.properties` is read on top of them.
 */
class Configuration(
    private val values: Map<String, String> = emptyMap(),
    private val environment: Map<String, String> = emptyMap(),
) {
    operator fun get(key: String): String? = environment[environmentName(key)] ?: values[key]

    /** The active profiles, from `kiwi.profile` or `KIWI_PROFILE`. */
    val profiles: Set<String> get() = split(get("kiwi.profile"))

    /** Whether something marked `@Profile(*wanted)` should load. */
    fun matches(vararg wanted: String): Boolean = wanted.any {
        if (it.startsWith("!")) it.drop(1) !in profiles else it in profiles
    }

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
            val environment = System.getenv()
            val values = HashMap<String, String>()
            fun read(name: String) {
                val properties = Properties()
                loader.getResourceAsStream(name)?.reader(Charsets.UTF_8)?.use(properties::load)
                File(name).takeIf { it.isFile }?.reader(Charsets.UTF_8)?.use(properties::load)
                properties.stringPropertyNames().forEach { values[it] = properties.getProperty(it) }
            }
            read("kiwi.properties")
            val profile = environment[environmentName("kiwi.profile")] ?: values["kiwi.profile"]
            split(profile).forEach { read("kiwi-$it.properties") }
            return Configuration(values, environment)
        }

        private fun split(profiles: String?): Set<String> =
            profiles.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

        fun environmentName(key: String): String =
            key.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").replace('.', '_').replace('-', '_').uppercase()
    }
}

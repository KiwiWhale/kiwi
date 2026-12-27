package io.github.kiwiwhale.kiwi.di

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Config
import java.io.File
import java.net.JarURLConnection
import kotlin.reflect.KClass

internal fun scanComponents(root: KClass<*>): List<KClass<*>> = scan(root) {
    it.isAnnotationPresent(Component::class.java) || it.isAnnotationPresent(Config::class.java)
}

/** Every class in the package of [root], or below it, that [wanted] accepts. */
internal fun scan(root: KClass<*>, wanted: (Class<*>) -> Boolean): List<KClass<*>> {
    val loader = root.java.classLoader
    val path = root.java.packageName.replace('.', '/')
    if (path.isEmpty()) throw KiwiException("${root.simpleName} must be inside a package")

    return loader.getResources(path).asSequence()
        .flatMap { url ->
            when (url.protocol) {
                "file" -> {
                    val directory = File(url.toURI())
                    directory.walk().filter { it.isFile }
                        .map { "$path/${it.relativeTo(directory).invariantSeparatorsPath}" }
                        .toList()
                }
                "jar" -> {
                    val connection = url.openConnection() as JarURLConnection
                    connection.useCaches = false
                    connection.jarFile.use { jar ->
                        jar.entries().asSequence().map { it.name }.filter { it.startsWith("$path/") }.toList()
                    }
                }
                else -> throw KiwiException("Cannot scan $url")
            }.asSequence()
        }
        .filter { it.endsWith(".class") }
        .map { it.removeSuffix(".class").replace('/', '.') }
        .distinct()
        .sorted()
        .map { Class.forName(it, false, loader) }
        .filter(wanted)
        .map { it.kotlin }
        .toList()
}

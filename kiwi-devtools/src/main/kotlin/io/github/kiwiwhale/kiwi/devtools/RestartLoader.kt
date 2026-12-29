package io.github.kiwiwhale.kiwi.devtools

import java.io.File
import java.net.URL
import java.net.URLClassLoader
import java.util.Collections
import java.util.Enumeration

/** Loads what is in [directories] itself, so that a new loader sees new code. The rest stays with [parent]. */
internal class RestartLoader(directories: List<File>, parent: ClassLoader) :
    URLClassLoader(directories.map { it.toURI().toURL() }.toTypedArray(), parent) {

    override fun loadClass(name: String, resolve: Boolean): Class<*> = synchronized(getClassLoadingLock(name)) {
        val type = findLoadedClass(name)
            ?: if (findResource(name.replace('.', '/') + ".class") != null) findClass(name)
            else return super.loadClass(name, resolve)
        if (resolve) resolveClass(type)
        type
    }

    override fun getResource(name: String): URL? = findResource(name) ?: super.getResource(name)

    // The parent has the same directories, so each file must be listed once.
    override fun getResources(name: String): Enumeration<URL> {
        val all = findResources(name).toList() + parent.getResources(name).toList()
        return Collections.enumeration(all.distinctBy { it.toString() })
    }
}

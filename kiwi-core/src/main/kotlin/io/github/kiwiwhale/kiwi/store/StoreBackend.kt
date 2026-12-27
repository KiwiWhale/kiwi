package io.github.kiwiwhale.kiwi.store

import io.github.kiwiwhale.kiwi.config.Configuration

/** Where a [Store] keeps its values. */
interface StoreBackend : AutoCloseable {
    operator fun get(key: String): String?

    operator fun set(key: String, value: String)

    fun remove(key: String)

    /** The keys that start with [prefix], sorted. */
    fun keys(prefix: String): List<String>

    override fun close() {}
}

/** A backend another module offers, chosen with `kiwi.store=<name>`. Found with `ServiceLoader`. */
interface StoreProvider {
    val name: String

    fun create(configuration: Configuration): StoreBackend
}

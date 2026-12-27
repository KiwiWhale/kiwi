package io.github.kiwiwhale.kiwi.exposed.table

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.exposed.ExposedDatabase
import io.github.kiwiwhale.kiwi.exposed.annotation.Table
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.plugin.Plugin
import io.github.kiwiwhale.kiwi.plugin.PluginInstance
import java.lang.reflect.Modifier
import kotlin.reflect.KClass

internal class TableCreator(private val application: Application) : PluginInstance {
    override suspend fun prepare() {
        val tables = application.annotated(Table::class).map(::tableOf)
        if (tables.isEmpty() || application.configuration["database.createTables"] == "false") return
        val database = application.container.find(ExposedDatabase::class) as ExposedDatabase?
            ?: throw KiwiException("@Table needs a database: set database.type or database.url")
        database.create(*tables.toTypedArray())
        Log("kiwi.exposed").info("Tables ready: ${tables.joinToString { it.tableName }}")
    }

    // Read through Java so that a private object works too.
    private fun tableOf(type: KClass<*>): ExposedTable {
        val field = type.java.declaredFields.firstOrNull { it.name == "INSTANCE" && Modifier.isStatic(it.modifiers) }
        field?.isAccessible = true
        return field?.get(null) as? ExposedTable
            ?: throw KiwiException("@Table goes on an object that is an Exposed table: ${type.qualifiedName}")
    }
}

internal object TableSupport : Plugin<Unit, TableCreator> {
    override fun create(application: Application, configure: Unit.() -> Unit) = TableCreator(application)
}

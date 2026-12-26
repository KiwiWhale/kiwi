package io.github.kiwiwhale.kiwi.exposed.annotation

/**
 * Creates this table at startup if it doesn't exist. Put it on an `object` that is an Exposed table.
 * In a file that imports this, write Exposed's own `Table` as `ExposedTable`.
 */
@Target(AnnotationTarget.CLASS)
annotation class Table

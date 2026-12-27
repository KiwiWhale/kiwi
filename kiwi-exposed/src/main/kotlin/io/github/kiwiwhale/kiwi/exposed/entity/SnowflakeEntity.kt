package io.github.kiwiwhale.kiwi.exposed.entity

import io.github.kiwiwhale.kiwi.exposed.table.SnowflakeTable
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.dao.LongEntityClass

/** An entity of a [SnowflakeTable]. */
abstract class SnowflakeEntity(id: EntityID<Long>, table: SnowflakeTable) : TimestampedEntity(id, table) {
    /** The Discord id this row belongs to. */
    val snowflake: String get() = id.value.toString()
}

/** `companion object : SnowflakeEntityClass<Server>(Servers)` */
abstract class SnowflakeEntityClass<E : SnowflakeEntity>(table: SnowflakeTable) : LongEntityClass<E>(table) {
    fun findById(discordId: String): E? = findById(discordId.toLong())

    /** The row of this Discord id, made with [init] if it isn't there. */
    fun getOrCreate(discordId: String, init: E.() -> Unit = {}): E =
        findById(discordId) ?: new(discordId.toLong(), init)
}

package io.github.kiwiwhale.kiwi.exposed

import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.dao.EntityBatchUpdate
import org.jetbrains.exposed.v1.dao.LongEntity
import org.jetbrains.exposed.v1.dao.LongEntityClass
import java.time.Instant

/** An entity of a table with [Timestamps]. `updatedAt` moves forward when a change is saved. */
abstract class TimestampedEntity(id: EntityID<Long>, private val timestamps: Timestamps) : LongEntity(id) {
    val createdAt: Instant by timestamps.createdAt
    val updatedAt: Instant by timestamps.updatedAt

    @Suppress("UNCHECKED_CAST")
    override fun flush(batch: EntityBatchUpdate?): Boolean {
        // Written straight into the pending values, so saving doesn't schedule another save.
        if (writeValues.isNotEmpty()) writeValues[timestamps.updatedAt as Column<Any?>] = Instant.now()
        return super.flush(batch)
    }
}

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

/** An entity of a [MemberTable]. */
abstract class MemberEntity(id: EntityID<Long>, table: MemberTable) : TimestampedEntity(id, table) {
    var guildId: String by table.guildId
    var userId: String by table.userId
}

/** `companion object : MemberEntityClass<Wallet>(Wallets)` */
abstract class MemberEntityClass<E : MemberEntity>(private val members: MemberTable) : LongEntityClass<E>(members) {
    fun findMember(guildId: String, userId: String): E? =
        find { (members.guildId eq guildId) and (members.userId eq userId) }.firstOrNull()

    /** The member's row, made with [init] if it isn't there. */
    fun getOrCreate(guildId: String, userId: String, init: E.() -> Unit = {}): E =
        findMember(guildId, userId) ?: new {
            this.guildId = guildId
            this.userId = userId
            init()
        }

    /** Every saved member of a server. */
    fun inGuild(guildId: String): List<E> = find { members.guildId eq guildId }.toList()
}

package io.github.kiwiwhale.kiwi.exposed.entity

import io.github.kiwiwhale.kiwi.exposed.table.MemberTable
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.dao.LongEntityClass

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

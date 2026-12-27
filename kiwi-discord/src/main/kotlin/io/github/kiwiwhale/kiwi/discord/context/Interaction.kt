package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.entity.parseMember
import io.github.kiwiwhale.kiwi.discord.entity.parseUser
import io.github.kiwiwhale.kiwi.discord.interaction.Waiters
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject

internal class Interaction(
    val json: JsonObject, val clicks: Waiters<ComponentContext> = Waiters(),
    val submits: Waiters<ModalContext> = Waiters(),
) {
    val id: String = json.string("id")
    val data: JsonObject = json.obj("data") ?: JsonObject(emptyMap())
    private val memberJson = json.obj("member")
    val user: User = parseUser(memberJson?.obj("user") ?: json.obj("user")!!)
    val guildId: String? = json.stringOrNull("guild_id")
    val member: Member? = memberJson?.let { parseMember(it, guildId = guildId) }

    /** Who started the interaction behind this message. Discord fills it in, unlike anything a custom_id carries. */
    val invokerId: String?
        get() = json.obj("message")?.obj("interaction_metadata")?.obj("user")?.stringOrNull("id")

    fun resolved(kind: String, id: String): JsonObject? = data.obj("resolved")?.obj(kind)?.obj(id)
}

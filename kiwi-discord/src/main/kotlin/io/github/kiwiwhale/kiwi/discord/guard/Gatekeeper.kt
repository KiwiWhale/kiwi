package io.github.kiwiwhale.kiwi.discord.guard

import io.github.kiwiwhale.kiwi.discord.cache.Cache
import io.github.kiwiwhale.kiwi.discord.command.Guards
import io.github.kiwiwhale.kiwi.discord.context.CallContext
import io.github.kiwiwhale.kiwi.discord.context.InteractionContext
import io.github.kiwiwhale.kiwi.discord.context.Replies
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass

/** Decides whether a caller may run a handler, and keeps the cooldowns. */
internal class Gatekeeper(
    private val owners: Set<String>,
    private val cache: Cache,
    private val replies: Replies,
    private val checks: Map<KClass<out Annotation>, GuardCheck<Annotation>>,
) {
    private val cooldowns = ConcurrentHashMap<String, Long>()
    private val locks = ConcurrentHashMap.newKeySet<String>()

    /** Takes the lock of a handler that has one and returns how to give it back, or null when it is taken. */
    fun lock(context: CallContext, key: String, guards: Guards): (() -> Unit)? {
        val name = guards.lock ?: return {}
        val held = "${name.ifEmpty { key }}:${context.user.id}"
        return if (locks.add(held)) ({ val _ = locks.remove(held) }) else null
    }

    /** Why not, or null to go ahead. */
    suspend fun refusal(context: CallContext, key: String, guards: Guards): String? {
        val interaction = (context as? InteractionContext)?.interaction
        val guildId = context.guildId
        val needsServer =
            guards.guildOnly || guards.sameVoice || guards.permissions.isNotEmpty() || guards.roles.isNotEmpty()
        if (needsServer && guildId == null) return replies.find(interaction, "guildOnly") ?: replies.messages.guildOnly

        val member = context.member
        val forbidden = guards.permissions.any { member?.has(it) != true } ||
            guards.roles.isNotEmpty() && !hasRole(guildId!!, member, guards.roles)
        if (forbidden) return replies.find(interaction, "missingPermission") ?: replies.messages.missingPermission

        if (guards.ownerOnly && context.user.id !in owners) {
            return replies.find(interaction, "notOwner") ?: replies.messages.notOwner
        }
        if (guards.botPermissions.isNotEmpty()) {
            val granted = if (interaction != null) {
                interaction.json.stringOrNull("app_permissions")?.toLongOrNull() ?: 0
            } else {
                // Unknown for a message until the bot's own member is cached, so Discord gets to decide.
                val self = cache.self?.id
                val known = if (self == null || guildId == null) null
                else cache.permissions(guildId, self, context.channelId)
                known?.fold(0L) { all, p -> all or p.bit } ?: Permission.ADMINISTRATOR.bit
            }
            val missing = guards.botPermissions.filter {
                granted and Permission.ADMINISTRATOR.bit == 0L && granted and it.bit == 0L
            }
            if (missing.isNotEmpty()) {
                val names = missing.joinToString { it.name }
                return replies.find(interaction, "missingBotPermission", "permissions" to names)
                    ?: replies.messages.missingBotPermission(names)
            }
        }
        if (guards.invokerOnly && interaction != null && interaction.invokerId != context.user.id) {
            return replies.notInvoker(interaction)
        }
        if (guards.sameVoice && !sharesVoice(guildId!!, context.user.id)) {
            return replies.find(interaction, "voiceChannel") ?: replies.messages.voiceChannel
        }
        for (annotation in guards.custom) {
            checks.getValue(annotation.annotationClass).refuse(context, annotation)?.let { return it }
        }

        // Last, so that someone who is turned away doesn't use up their cooldown.
        val cooldown = guards.cooldown ?: return null
        val now = System.nanoTime()
        var left = 0L
        cooldowns.compute("$key:${context.user.id}") { _, until ->
            if (until != null && until > now) {
                left = until - now
                until
            } else now + cooldown.inWholeNanoseconds
        }
        if (cooldowns.size > 10_000) cooldowns.values.removeIf { it <= now }
        if (left <= 0) return null
        val wait = (left + 999_999_999) / 1_000_000_000
        return replies.find(interaction, "cooldown", "seconds" to wait) ?: replies.messages.cooldown(wait)
    }

    private fun sharesVoice(guildId: String, userId: String): Boolean {
        val mine = cache.voiceState(guildId, userId)?.channelId ?: return false
        val bots = cache.self?.id?.let { cache.voiceState(guildId, it)?.channelId }
        return bots == null || bots == mine
    }

    private fun hasRole(guildId: String, member: Member?, wanted: Set<String>): Boolean {
        if (member == null) return false
        if (member.permissions and Permission.ADMINISTRATOR.bit != 0L) return true
        return member.roleIds.any { id ->
            id in wanted || cache.role(guildId, id)?.name?.let { name -> wanted.any { it.equals(name, true) } } == true
        }
    }
}

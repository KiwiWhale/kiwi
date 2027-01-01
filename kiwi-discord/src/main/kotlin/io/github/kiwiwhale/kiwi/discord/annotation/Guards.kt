package io.github.kiwiwhale.kiwi.discord.annotation

import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.guard.GuardCheck
import kotlin.reflect.KClass

@Target(AnnotationTarget.FUNCTION)
annotation class RequirePermission(vararg val value: Permission)

@Target(AnnotationTarget.FUNCTION)
annotation class GuildOnly

/** Only the person whose interaction created the message may use this button or select menu. */
@Target(AnnotationTarget.FUNCTION)
annotation class InvokerOnly

/** Permissions the bot itself needs in the channel. Also added to the invite link. */
@Target(AnnotationTarget.FUNCTION)
annotation class RequireBotPermission(vararg val value: Permission)

/** The caller has to be in a voice channel, and in the bot's one if the bot is in one. */
@Target(AnnotationTarget.FUNCTION)
annotation class SameVoice

/**
 * Cancels the handler when it runs longer than this, such as `10s` or `2m`, and tells the user.
 * Only suspending code can be cancelled; a blocking call is waited for.
 */
@Target(AnnotationTarget.FUNCTION)
annotation class Timeout(val value: String)

/**
 * One run at a time for each user: a second click or command is refused until the first is done.
 * Handlers that share a [name] share the lock.
 */
@Target(AnnotationTarget.FUNCTION)
annotation class Lock(val name: String = "")

/** Only the users in `discord.owners`. */
@Target(AnnotationTarget.FUNCTION)
annotation class OwnerOnly

/** Per user. */
@Target(AnnotationTarget.FUNCTION)
annotation class Cooldown(val seconds: Int)

/** Only members with one of these roles, given by id or name. Administrators always pass. */
@Target(AnnotationTarget.FUNCTION)
annotation class RequireRole(vararg val value: String)

/** Asks the caller with buttons before a command runs, and does nothing unless they agree. */
@Target(AnnotationTarget.FUNCTION)
annotation class Confirm(val question: String, val yes: String = "Confirm", val no: String = "Cancel")

/** Turns an annotation of yours into a rule for handlers, decided by [check], which is a `@Component`. */
@Target(AnnotationTarget.ANNOTATION_CLASS)
annotation class Guard(val check: KClass<out GuardCheck<*>>)

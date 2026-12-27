package io.github.kiwiwhale.kiwi.discord.form

import io.github.kiwiwhale.kiwi.discord.context.*
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.message.ModalBuilder
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.discord.variable.Viewer
import kotlinx.coroutines.*
import kotlinx.coroutines.selects.select
import kotlinx.serialization.json.*
import kotlin.reflect.KClass
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

internal suspend fun <T : Any> InteractionContext.askForm(
    type: KClass<T>, title: String, initial: T?, timeout: Duration,
): T? {
    val schema = FormSchema(type)
    val locale = interaction.json.stringOrNull("locale")
    // Discord closes an interaction after 3 seconds, and it is deferred, too late for a modal, after 2.
    val viewer = Viewer(user, member, guildId, TimeSource.Monotonic.markNow() + 1500.milliseconds)
    val key = rememberKey(type, user.id)
    val prepared = schema.prepare(
        initial,
        remembered = client.store[key]?.let(::decode).orEmpty(),
        hint = { label, required ->
            val text = if (required) "kiwi.placeholder" else "kiwi.placeholderOptional"
            client.translations.find(text, locale, "field" to label) ?: defaultHint(locale, label, required)
        },
        fill = { client.variables.fill(it, viewer, emptyMap()) },
        choices = { client.variables.choices(it, viewer) },
    )
    schema.unfillable(prepared)?.let { label ->
        responder.fail(
            client.translations.find("kiwi.noChoices", locale, "field" to label)
                ?: "There is nothing to choose for \"$label\" yet.",
        )
        return null
    }
    val heading = client.variables.fill(title, Viewer(user, member, guildId), emptyMap())
    val submitted = askPages(schema.pages, heading, timeout, locale) { page -> { schema.show(this, prepared, page) } }
        ?: return null
    schema.remembered(submitted)?.let { client.store[key] = encode(it) }
    val answer = schema.read(submitted)
    answer.invalid?.let { label ->
        responder.fail(
            client.translations.find("kiwi.invalidField", locale, "field" to label)
                ?: "Check the value of \"$label\" and try again.",
        )
    }
    return answer.value
}

// Discord can't answer a modal with another, so a button leads from each page to the next.
private suspend fun InteractionContext.askPages(
    pages: Int, title: String, timeout: Duration, locale: String?,
    page: (Int) -> ModalBuilder.() -> Unit,
): List<ModalContext>? {
    val submitted = ArrayList<ModalContext>()
    var prompt: Responder? = null
    try {
        for (index in 0 until pages) {
            val heading = if (pages > 1) "${title.take(38)} (${index + 1}/$pages)" else title.take(45)
            val modal = if (index == 0) awaitModalFrom(interaction, responder, heading, timeout, page(index))
            else {
                val next = "kiwi:${interaction.id}:page$index"
                var click = awaitComponent(next, timeout = timeout) {
                    val step = message {
                        content = "($index/$pages)"
                        ephemeral = true
                        row { button(next, client.translations.find("kiwi.next", locale) ?: if (locale == "ko") "계속" else "Continue") }
                    }
                    if (prompt == null) {
                        prompt = responder
                        responder.reply(step)
                    } else {
                        responder.update(step)
                    }
                } ?: return null
                // A closed modal says nothing, so the button is listened to while the modal is open.
                var answered: ModalContext? = null
                while (answered == null) {
                    val [sent, again] = coroutineScope {
                        val again = async(start = CoroutineStart.UNDISPATCHED) { awaitComponent(next, timeout = timeout) {} }
                        val modal = async(start = CoroutineStart.UNDISPATCHED) {
                            awaitModalFrom(click.interaction, click.responder, heading, timeout, page(index))
                        }
                        select {
                            modal.onAwait { it to null }
                            again.onAwait { null to it }
                        }.also { coroutineContext.cancelChildren() }
                    }
                    answered = sent
                    if (sent == null) click = again ?: return null
                }
                answered
            } ?: return null
            // The submitted modal is a new interaction, and whatever is said from here on answers it.
            modal.responder.ephemeralByDefault = responder.ephemeralByDefault
            responder = modal.responder
            submitted += modal
        }
        return submitted
    } finally {
        // The button is of no use any more, whether the last page was sent or nobody came back.
        withContext(NonCancellable) { runCatching { prompt?.delete() } }
    }
}

private fun encode(values: Map<String, String>) =
    buildJsonObject { values.forEach { (name, value) -> put(name, value) } }.toString()

private fun decode(text: String): Map<String, String> = runCatching {
    Json.parseToJsonElement(text).jsonObject.mapValues { it.value.jsonPrimitive.content }
}.getOrDefault(emptyMap())

private fun defaultHint(locale: String?, label: String, required: Boolean): String {
    if (locale == "ko") {
        val last = label.last()
        val text = when {
            last !in '가'..'힣' -> "$label 입력"
            last == '요' || last == '까' -> "여기에 입력해 주세요"
            (last - '가') % 28 == 0 -> "${label}를 입력해 주세요"
            else -> "${label}을 입력해 주세요"
        }
        return if (required) text else "$text (선택)"
    }
    // "What happened" reads on as "Enter what happened", while "ID" keeps its capitals.
    val named = if (label.getOrNull(1)?.isUpperCase() == true) label else label.replaceFirstChar { it.lowercase() }
    return if (required) "Enter $named" else "Enter $named (optional)"
}

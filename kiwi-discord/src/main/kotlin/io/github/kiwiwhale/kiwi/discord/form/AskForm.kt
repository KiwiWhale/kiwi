package io.github.kiwiwhale.kiwi.discord.form

import io.github.kiwiwhale.kiwi.discord.context.InteractionContext
import io.github.kiwiwhale.kiwi.discord.context.awaitModalFrom
import io.github.kiwiwhale.kiwi.discord.context.rememberKey
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.variable.Viewer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.reflect.KClass
import kotlin.time.Duration

internal suspend fun <T : Any> InteractionContext.askForm(
    type: KClass<T>, title: String, initial: T?, timeout: Duration,
): T? {
    val schema = FormSchema(type)
    val locale = interaction.json.stringOrNull("locale")
    val viewer = Viewer(user, member, guildId)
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
    val shown = client.variables.fill(title, viewer, emptyMap()).take(45)
    val submitted = awaitModalFrom(interaction, responder, shown, timeout) { schema.show(this, prepared) }
        ?: return null
    schema.remembered(submitted)?.let { client.store[key] = encode(it) }
    // The submitted modal is a new interaction, and whatever is said from here on answers it.
    submitted.responder.ephemeralByDefault = responder.ephemeralByDefault
    responder = submitted.responder
    val answer = schema.read(submitted)
    answer.invalid?.let { label ->
        responder.fail(
            client.translations.find("kiwi.invalidField", locale, "field" to label)
                ?: "Check the value of \"$label\" and try again.",
        )
    }
    return answer.value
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

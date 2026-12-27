package io.github.kiwiwhale.kiwi.discord.form

import io.github.kiwiwhale.kiwi.discord.context.InteractionContext
import io.github.kiwiwhale.kiwi.discord.context.awaitModalFrom
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlin.reflect.KClass
import kotlin.time.Duration

internal suspend fun <T : Any> InteractionContext.askForm(
    type: KClass<T>, title: String, initial: T?, timeout: Duration,
): T? {
    val schema = FormSchema(type)
    val submitted = awaitModalFrom(interaction, responder, title, timeout) { schema.show(this, initial) } ?: return null
    // The submitted modal is a new interaction, and whatever is said from here on answers it.
    submitted.responder.ephemeralByDefault = responder.ephemeralByDefault
    responder = submitted.responder
    val answer = schema.read(submitted)
    answer.invalid?.let { label ->
        val locale = interaction.json.stringOrNull("locale")
        responder.fail(
            client.translations.find("kiwi.invalidField", locale, "field" to label)
                ?: "Check the value of \"$label\" and try again.",
        )
    }
    return answer.value
}

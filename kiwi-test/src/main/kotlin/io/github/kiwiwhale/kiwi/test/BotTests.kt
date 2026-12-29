package io.github.kiwiwhale.kiwi.test

import io.github.kiwiwhale.kiwi.check.Suite
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.check.tests
import io.github.kiwiwhale.kiwi.discord.bot.DiscordConfig
import kotlinx.serialization.json.jsonPrimitive
import kotlin.reflect.KClass

class BotSuite @PublishedApi internal constructor(
    private val suite: Suite,
    private val root: KClass<*>,
    private val configuration: Map<String, String>,
    private val setup: DiscordConfig.() -> Unit,
) {
    /** A test with a bot of its own. */
    fun test(name: String, block: suspend KiwiTestBot.() -> Unit) =
        suite.test(name) { runBot(root, configuration, setup, block) }

    fun skip(name: String, block: suspend KiwiTestBot.() -> Unit) =
        suite.skip(name) { runBot(root, configuration, setup, block) }
}

/** Tests of one bot, written as blocks: `val pingTests = botTests<MyBot>("ping") { test("pong") { ... } }`. */
inline fun <reified T : Any> botTests(
    name: String,
    configuration: Map<String, String> = emptyMap(),
    noinline setup: DiscordConfig.() -> Unit = {},
    noinline build: BotSuite.() -> Unit,
): Suite = tests(name) { BotSuite(this, T::class, configuration, setup).build() }

/** The reply holds [text], in its content, an embed or a text block. */
infix fun Response.shouldReply(text: String) {
    val embedded = embeds.flatMap { embed -> listOf("title", "description").mapNotNull { embed[it]?.jsonPrimitive?.content } }
    val shown = listOfNotNull(content) + texts + embedded
    assertTrue(shown.any { text in it }, "\"$text\" is not in the reply: $shown")
}

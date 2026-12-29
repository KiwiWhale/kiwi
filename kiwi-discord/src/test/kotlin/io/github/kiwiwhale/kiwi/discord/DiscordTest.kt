package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.check.assertNull
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.command.CommandBuilder
import io.github.kiwiwhale.kiwi.discord.command.registrationPayload
import io.github.kiwiwhale.kiwi.discord.command.validateCommands
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.discord.http.HttpReply
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import io.github.kiwiwhale.kiwi.discord.interaction.IdPattern
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlinx.coroutines.runBlocking

class DiscordTest {
    @Test
    fun `matches custom id patterns`() {
        val pattern = IdPattern("vote:{poll}:{choice}")
        assertEquals(mapOf("poll" to "7", "choice" to "yes"), pattern.match("vote:7:yes"))
        assertNull(pattern.match("vote:7"))
    }

    @Test
    fun `rejects invalid command names`() {
        val command = CommandBuilder("Bad Name", "x").apply { execute { } }.build()
        assertFailsWith<KiwiException> { validateCommands(listOf(command)) }
    }

    @Test
    fun `nests subcommands`() {
        val commands = listOf("tag add", "tag remove").map { CommandBuilder(it, "d").apply { execute { } }.build() }
        val payload = registrationPayload(commands, global = true).single().toString()
        assertTrue("\"name\":\"tag\"" in payload && "\"name\":\"remove\"" in payload)
    }

    @Test
    fun `never pings by default`() {
        assertTrue("\"parse\":[]" in message { content = "@everyone" }.json.toString())
    }

    @Test
    fun `rejects unsafe file names`() {
        assertFailsWith<KiwiException> { message { file("a\"\r\nb.txt", "x") } }
        assertFailsWith<KiwiException> { message { file("../secret", "x") } }
        assertTrue("attachments" !in message { content = "hi" }.json)
    }

    @Test
    fun `retries after a rate limit`() = runBlocking {
        var calls = 0
        val rest = RestClient {
            if (++calls == 1) HttpReply(429, """{"retry_after":0.01}""") else HttpReply(200, "{}")
        }
        rest.request("POST", "/channels/1/messages")
        assertEquals(2, calls)
    }

    @Test
    fun `hides interaction tokens in errors`() = runBlocking {
        val rest = RestClient { HttpReply(400, "bad") }
        val error = assertFailsWith<DiscordHttpException> {
            rest.request("POST", "/interactions/123/secret-token/callback")
        }
        assertTrue("secret-token" !in error.message!!)
    }
}

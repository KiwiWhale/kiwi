package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.action.delete
import io.github.kiwiwhale.kiwi.discord.action.edit
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.reply
import io.github.kiwiwhale.kiwi.discord.action.send
import io.github.kiwiwhale.kiwi.discord.annotation.Ephemeral
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.message.ModalData
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.Upload
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.discord.message.modal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val EPHEMERAL_FLAG = 64

/** Picks the right endpoint for each reply depending on what was already sent. */
internal class Responder(
    private val rest: RestClient,
    private val applicationId: String,
    private val interactionId: String,
    private val token: String,
    var ephemeralByDefault: Boolean,
) {
    private enum class State { NONE, DEFERRED, DEFERRED_UPDATE, REPLIED }

    private val mutex = Mutex()
    private var state = State.NONE
    private var deferredEphemeral = false

    /** How many messages or modals the user has been sent. Deferring doesn't count. */
    var delivered = 0
        private set

    /** Completes once Discord has an answer of any kind. */
    val answered = CompletableDeferred<Unit>()

    private val original get() = "/webhooks/$applicationId/$token/messages/@original"

    suspend fun reply(message: OutgoingMessage) {
        send(message)
    }

    /** Replies and returns the path that edits that reply. */
    suspend fun send(message: OutgoingMessage): String = locked {
        val ephemeral = message.ephemeral || ephemeralByDefault
        when (state) {
            State.NONE -> {
                callback(4, message.json.withFlags(ephemeral), message.files)
                state = State.REPLIED
                original
            }
            State.DEFERRED -> {
                if (ephemeral && !deferredEphemeral) {
                    throw KiwiException("The reply was already deferred publicly. Add @Ephemeral to the handler.")
                }
                rest.request("PATCH", original, message.editJson, message.files)
                delivered++
                state = State.REPLIED
                original
            }
            State.DEFERRED_UPDATE, State.REPLIED -> followUpNow(message.json.withFlags(ephemeral), message.files)
        }
    }

    suspend fun followUp(message: OutgoingMessage) = reply(message)

    suspend fun edit(message: OutgoingMessage, path: String = original) = exclusive {
        if (state == State.NONE) {
            callback(4, message.json.withFlags(message.ephemeral || ephemeralByDefault), message.files)
        } else {
            rest.request("PATCH", path, message.editJson, message.files)
            delivered++
        }
        state = State.REPLIED
    }

    suspend fun update(message: OutgoingMessage) = exclusive {
        if (state == State.NONE) callback(7, message.editJson, message.files)
        else {
            rest.request("PATCH", original, message.editJson, message.files)
            delivered++
        }
        state = State.REPLIED
    }

    suspend fun defer(ephemeral: Boolean) = exclusive {
        if (state == State.NONE) deferNow(ephemeral)
    }

    suspend fun deferUpdate() = exclusive {
        if (state == State.NONE) deferUpdateNow()
    }

    suspend fun autoDefer(update: Boolean) = exclusive {
        if (state != State.NONE) return@exclusive
        if (update) deferUpdateNow() else deferNow(ephemeralByDefault)
    }

    suspend fun modal(modal: ModalData) = exclusive {
        if (state != State.NONE) {
            throw KiwiException("A modal must be the first response. Show it before any reply, defer or slow work.")
        }
        callback(9, modal.json)
        state = State.REPLIED
    }

    suspend fun choices(json: JsonObject) = exclusive {
        callback(8, json)
        state = State.REPLIED
    }

    suspend fun delete() = exclusive { rest.request("DELETE", original) }

    /** Acknowledges handlers that returned without answering. */
    suspend fun finish(component: Boolean) = exclusive {
        when {
            state == State.NONE && component -> deferUpdateNow()
            state == State.NONE -> {
                callback(4, message { content = "✅" }.json.withFlags(true))
                state = State.REPLIED
            }
            state == State.DEFERRED -> {
                rest.request("PATCH", original, message { content = "✅" }.json)
                state = State.REPLIED
            }
        }
    }

    suspend fun fail(text: String) = fail(message { content = text })

    /** Sends privately, even if the reply was deferred publicly. */
    suspend fun fail(message: OutgoingMessage) = exclusive {
        val json = message.json.withFlags(true)
        when (state) {
            State.NONE -> callback(4, json, message.files)
            State.DEFERRED -> {
                rest.request("PATCH", original, message.editJson, message.files)
                delivered++
            }
            else -> followUpNow(json, message.files)
        }
        state = State.REPLIED
    }

    private suspend fun deferNow(ephemeral: Boolean) {
        callback(5, JsonObject(emptyMap()).withFlags(ephemeral))
        state = State.DEFERRED
        deferredEphemeral = ephemeral
    }

    private suspend fun deferUpdateNow() {
        callback(6, null)
        state = State.DEFERRED_UPDATE
    }

    private suspend fun followUpNow(json: JsonObject, files: List<Upload> = emptyList()): String {
        val sent = rest.request("POST", "/webhooks/$applicationId/$token", json, files) as? JsonObject
        delivered++
        val id = sent?.stringOrNull("id") ?: return original
        return "/webhooks/$applicationId/$token/messages/$id"
    }

    private suspend fun callback(type: Int, data: JsonObject?, files: List<Upload> = emptyList()) {
        rest.request("POST", "/interactions/$interactionId/$token/callback", buildJsonObject {
            put("type", type)
            if (data != null) put("data", data)
        }, files)
        // Types 5 and 6 only acknowledge.
        if (type != 5 && type != 6) delivered++
    }

    private fun JsonObject.withFlags(ephemeral: Boolean): JsonObject {
        if (!ephemeral) return this
        val flags = (int("flags") ?: 0) or EPHEMERAL_FLAG
        return JsonObject(this + ("flags" to JsonPrimitive(flags)))
    }

    private suspend fun exclusive(block: suspend () -> Unit): Unit = locked { block() }

    // A cancelled request may still have reached Discord, so a response is never abandoned halfway.
    private suspend fun <T> locked(block: suspend () -> T): T = mutex.withLock {
        withContext(NonCancellable) {
            block().also { if (state != State.NONE) answered.complete(Unit) }
        }
    }
}

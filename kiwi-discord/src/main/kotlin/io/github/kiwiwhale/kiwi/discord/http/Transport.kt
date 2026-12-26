package io.github.kiwiwhale.kiwi.discord.http

import io.github.kiwiwhale.kiwi.discord.Upload
import kotlinx.coroutines.suspendCancellableCoroutine
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class HttpCall(
    val method: String,
    val path: String,
    val body: String? = null,
    val files: List<Upload> = emptyList(),
    val reason: String? = null,
    /** When set, the request is a plain form with one file instead of a JSON payload. */
    val form: Map<String, String> = emptyMap(),
)

data class HttpReply(val status: Int, val body: String = "", val headers: Map<String, String> = emptyMap())

fun interface HttpTransport {
    suspend fun send(call: HttpCall): HttpReply
}

internal suspend fun <T> CompletableFuture<T>.await(): T = suspendCancellableCoroutine { continuation ->
    whenComplete { value, error ->
        if (error == null) continuation.resume(value)
        else continuation.resumeWithException((error as? CompletionException)?.cause ?: error)
    }
    continuation.invokeOnCancellation { cancel(true) }
}

internal class JdkTransport(private val baseUrl: String, private val token: String) : HttpTransport {
    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .apply { if (baseUrl.startsWith("http://")) version(HttpClient.Version.HTTP_1_1) }
        .build()

    override suspend fun send(call: HttpCall): HttpReply {
        val boundary = "kiwi-" + UUID.randomUUID()
        val publisher = when {
            call.files.isNotEmpty() -> multipart(boundary, call.body.orEmpty(), call.files, call.form)
            call.body != null -> HttpRequest.BodyPublishers.ofString(call.body)
            else -> HttpRequest.BodyPublishers.noBody()
        }
        val type = if (call.files.isEmpty()) "application/json" else "multipart/form-data; boundary=$boundary"
        val request = HttpRequest.newBuilder(URI.create(baseUrl + call.path))
            .timeout(Duration.ofSeconds(if (call.files.isEmpty()) 30 else 120))
            .header("Authorization", "Bot $token")
            .header("User-Agent", "DiscordBot (https://github.com/KiwiWhale/kiwi, 1.0.0)")
            .header("Content-Type", type)
            .method(call.method, publisher)
            .apply {
                call.reason?.let {
                    header("X-Audit-Log-Reason", URLEncoder.encode(it.take(512), Charsets.UTF_8).replace("+", "%20"))
                }
            }
            .build()
        val response = client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).await()
        val headers = response.headers().map().entries.associate { it.key.lowercase() to it.value.first() }
        return HttpReply(response.statusCode(), response.body(), headers)
    }

    private fun contentType(filename: String) = when (filename.substringAfterLast('.').lowercase()) {
        "png", "apng" -> "image/png"
        "gif" -> "image/gif"
        "json" -> "application/json"
        else -> "application/octet-stream"
    }

    private fun multipart(
        boundary: String, payload: String, files: List<Upload>, form: Map<String, String>,
    ): HttpRequest.BodyPublisher {
        val parts = ArrayList<ByteArray>()
        fun part(disposition: String, type: String, content: ByteArray) {
            parts += ("--$boundary\r\nContent-Disposition: form-data; $disposition\r\n" +
                "Content-Type: $type\r\n\r\n").toByteArray()
            parts += content
            parts += "\r\n".toByteArray()
        }
        if (form.isEmpty()) {
            part("name=\"payload_json\"", "application/json", payload.toByteArray())
            files.forEachIndexed { index, file ->
                part("name=\"files[$index]\"; filename=\"${file.name}\"", "application/octet-stream", file.content)
            }
        } else {
            form.forEach { (name, value) -> part("name=\"$name\"", "text/plain; charset=utf-8", value.toByteArray()) }
            files.forEach { part("name=\"file\"; filename=\"${it.name}\"", contentType(it.name), it.content) }
        }
        parts += "--$boundary--\r\n".toByteArray()
        return HttpRequest.BodyPublishers.ofByteArrays(parts)
    }
}

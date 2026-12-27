package io.github.kiwiwhale.kiwi.metrics

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

/** `/health` and `/metrics` over HTTP, started when `kiwi.metrics.port` is set. */
internal class MetricsServer(
    private val metrics: Metrics, host: String, port: Int, private val ready: () -> Boolean,
) : AutoCloseable {
    private val server = HttpServer.create(InetSocketAddress(host, port), 0)

    val port: Int get() = server.address.port

    init {
        server.createContext("/metrics") { it.answer(200, metrics.render(), "text/plain; version=0.0.4") }
        server.createContext("/health") { exchange ->
            val checks = mapOf("started" to ready()) + metrics.health()
            val body = checks.entries.joinToString("") { "${it.key}: ${if (it.value) "up" else "down"}\n" }
            exchange.answer(if (checks.values.all { it }) 200 else 503, body, "text/plain")
        }
        server.start()
    }

    private fun HttpExchange.answer(status: Int, body: String, type: String) = use {
        val bytes = body.toByteArray()
        responseHeaders.add("Content-Type", "$type; charset=utf-8")
        sendResponseHeaders(status, bytes.size.toLong())
        responseBody.write(bytes)
    }

    override fun close() = server.stop(0)
}

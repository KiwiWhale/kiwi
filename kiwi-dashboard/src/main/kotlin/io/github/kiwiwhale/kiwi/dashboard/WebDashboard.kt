package io.github.kiwiwhale.kiwi.dashboard

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.settings.GuildSettings
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.time.KiwiTime
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

private const val COOKIE = "kiwi_session"
private const val LINK_MINUTES = 10L
private const val SESSION_MINUTES = 30L
private const val MAX_BODY = 64 * 1024

/**
 * Lets server managers edit `@Dashboard` settings in a browser. There is no password: [open] gives
 * someone who may manage the server a private link that works once.
 */
class WebDashboard internal constructor(
    private val sections: List<Section>,
    private val settings: () -> GuildSettings,
    private val time: () -> KiwiTime,
) : AutoCloseable {
    private class Grant(val guildId: String, val until: Instant, val token: String)

    private val log = Log("kiwi.dashboard")
    private val links = ConcurrentHashMap<String, Grant>()
    private val sessions = ConcurrentHashMap<String, Grant>()
    private val random = SecureRandom()
    private var server: HttpServer? = null

    /** Where the links point, or empty while the dashboard is off. */
    var address: String = ""
        private set

    /** Answers a command with a private link, if the caller has Manage Server. */
    suspend fun open(context: CommandContext) {
        val guildId = context.guildId
        if (guildId == null || context.member?.has(Permission.MANAGE_GUILD) != true) {
            context.reply("You need the Manage Server permission.", ephemeral = true)
            return
        }
        if (server == null) throw KiwiException("Set kiwi.dashboard.port to use the dashboard")
        val now = time().now()
        links.values.removeIf { !it.until.isAfter(now) }
        val key = secret()
        links[key] = Grant(guildId, now.plusSeconds(LINK_MINUTES * 60), secret())
        context.reply(
            "Settings of this server, for $LINK_MINUTES minutes. Don't share this link.\n<$address/login?key=$key>",
            ephemeral = true,
        )
    }

    internal fun start(host: String, port: Int, url: String?) {
        val http = HttpServer.create(InetSocketAddress(host, port), 0)
        address = url?.trimEnd('/') ?: "http://$host:${http.address.port}"
        if (!address.startsWith("https://") && host != "127.0.0.1" && host != "localhost" && host != "::1") {
            log.warn("The dashboard is open to the network without HTTPS. Put it behind a proxy that has it.")
        }
        http.executor = Executors.newFixedThreadPool(4) { Thread(it, "kiwi-dashboard").apply { isDaemon = true } }
        http.createContext("/") { exchange ->
            exchange.use {
                try {
                    route(it)
                } catch (e: Exception) {
                    log.error("The dashboard could not answer ${it.requestURI.path}", e)
                    val _ = runCatching { it.answer(500, message("Something went wrong. The bot's log says what.")) }
                }
            }
        }
        http.start()
        server = http
    }

    private fun route(exchange: HttpExchange) {
        val path = exchange.requestURI.path
        when {
            exchange.requestMethod == "GET" && path == "/login" -> {
                // Only the button uses the key up, so that a preview of the link doesn't.
                val key = parse(exchange.requestURI.rawQuery.orEmpty())["key"].orEmpty()
                exchange.answer(200, loginPage(key))
            }
            exchange.requestMethod == "POST" && path == "/login" -> login(exchange)
            exchange.requestMethod == "GET" && path == "/" -> {
                val session = session(exchange) ?: return exchange.expired()
                exchange.answer(200, render(session, if (exchange.requestURI.query == "saved") "Saved." else null))
            }
            exchange.requestMethod == "POST" && path == "/save" -> save(exchange)
            else -> exchange.answer(404, message("There is nothing here."))
        }
    }

    private fun login(exchange: HttpExchange) {
        val grant = exchange.form()?.get("key")?.let { links.remove(it) }
        if (grant == null || !grant.until.isAfter(time().now())) return exchange.expired()
        val id = secret()
        val now = time().now()
        sessions.values.removeIf { !it.until.isAfter(now) }
        sessions[id] = Grant(grant.guildId, now.plusSeconds(SESSION_MINUTES * 60), grant.token)
        val secure = if (address.startsWith("https://")) "; Secure" else ""
        exchange.responseHeaders.add(
            "Set-Cookie", "$COOKIE=$id; Path=/; HttpOnly; SameSite=Strict; Max-Age=${SESSION_MINUTES * 60}$secure",
        )
        exchange.redirect("/")
    }

    private fun save(exchange: HttpExchange) {
        val session = session(exchange) ?: return exchange.expired()
        val form = exchange.form() ?: return exchange.answer(413, message("That is too much text."))
        val token = form["_token"].orEmpty()
        if (!MessageDigest.isEqual(token.toByteArray(), session.token.toByteArray())) return exchange.expired()
        val section = sections.firstOrNull { it.name == form["_section"] }
            ?: return exchange.answer(404, message("There is nothing here."))
        val wrong = section.save(settings(), session.guildId, form)
        if (wrong == null) exchange.redirect("/?saved")
        else exchange.answer(400, render(session, "Nothing was saved: check $wrong."))
    }

    private fun render(session: Grant, note: String?) =
        settingsPage(sections.map { it to it.inputs(settings(), session.guildId) }, session.token, note)

    private fun session(exchange: HttpExchange): Grant? {
        val id = exchange.requestHeaders["Cookie"].orEmpty().flatMap { it.split(';') }
            .map { it.trim() }.firstOrNull { it.startsWith("$COOKIE=") }?.substringAfter('=') ?: return null
        return sessions[id]?.takeIf { it.until.isAfter(time().now()) }
    }

    private fun secret(): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))

    private fun HttpExchange.form(): Map<String, String>? {
        val body = requestBody.readNBytes(MAX_BODY + 1)
        return if (body.size > MAX_BODY) null else parse(body.decodeToString())
    }

    private fun parse(encoded: String): Map<String, String> = encoded.split('&').filter { it.isNotEmpty() }
        .associate {
            fun decode(part: String) = runCatching { URLDecoder.decode(part, Charsets.UTF_8) }.getOrDefault("")
            decode(it.substringBefore('=')) to decode(it.substringAfter('=', ""))
        }

    private fun HttpExchange.expired() =
        answer(403, message("This link has expired. Run the command in Discord again."))

    private fun HttpExchange.redirect(to: String) {
        responseHeaders.add("Location", to)
        headers()
        sendResponseHeaders(303, -1)
    }

    private fun HttpExchange.answer(status: Int, html: String) {
        val bytes = html.toByteArray()
        headers()
        responseHeaders.add("Content-Type", "text/html; charset=utf-8")
        sendResponseHeaders(status, bytes.size.toLong())
        responseBody.write(bytes)
    }

    private fun HttpExchange.headers() {
        responseHeaders.add("Cache-Control", "no-store")
        responseHeaders.add("Referrer-Policy", "no-referrer")
        responseHeaders.add("X-Content-Type-Options", "nosniff")
        responseHeaders.add(
            "Content-Security-Policy",
            "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; frame-ancestors 'none'",
        )
    }

    override fun close() {
        val http = server ?: return
        server = null
        http.stop(0)
        (http.executor as java.util.concurrent.ExecutorService).shutdown()
        links.clear()
        sessions.clear()
    }
}

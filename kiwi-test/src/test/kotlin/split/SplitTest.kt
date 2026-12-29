package split

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.metrics.Metrics
import io.github.kiwiwhale.kiwi.test.kiwiTest
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.time.Duration.Companion.seconds

@KiwiApplication
class SplitApp

@Component
class Pings {
    @Command("ping", "Ping")
    suspend fun ping(context: CommandContext) = context.reply("pong")
}

class MetricsTest {
    @Test
    fun rendersPrometheusText() {
        val metrics = Metrics()
        metrics.count("hits_total", "name" to "a\"b")
        metrics.count("hits_total", "name" to "a\"b")
        metrics.time("wait_seconds", 2.seconds)
        metrics.gauge("size") { 3 }
        metrics.check("db") { error("gone") }
        assertEquals("hits_total{name=\"a\\\"b\"} 2\nwait_seconds_count 1\nwait_seconds_sum 2.0\nsize 3\n", metrics.render())
        assertEquals(mapOf("db" to false), metrics.health())
    }

    @Test
    fun servesHealthAndCountsCommands() = kiwiTest<SplitApp>(configuration = mapOf("kiwi.metrics.port" to "0")) {
        slash("ping")
        fun get(path: String) = HttpClient.newHttpClient().send(
            HttpRequest.newBuilder(URI("http://127.0.0.1:${application.metricsPort}$path")).build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(200, get("/health").statusCode())
        val text = get("/metrics").body()
        assertTrue("kiwi_interactions_total{type=\"command\",name=\"ping\",outcome=\"ok\"} 1" in text, text)
    }
}

class ShardTest {
    private val two = mapOf("discord.shards" to "4", "discord.shardIds" to "2-3")

    @Test
    fun aProcessWithoutShardZeroRegistersNothing() = kiwiTest<SplitApp>(configuration = two) {
        assertTrue(!bot.isPrimary)
        assertEquals("shard2", application.instance)
        assertTrue(discord.calls.none { it.path.endsWith("/commands") })
    }

    @Test
    fun shardIdsNeedTheTotal() {
        val error = assertFailsWith<Exception> { kiwiTest<SplitApp>(configuration = mapOf("discord.shardIds" to "1")) {} }
        assertTrue("discord.shards" in error.message.orEmpty(), error.message)
    }
}

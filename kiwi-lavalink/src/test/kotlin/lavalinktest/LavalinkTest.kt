package lavalinktest

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.lavalink.model.LavalinkTrack
import io.github.kiwiwhale.kiwi.lavalink.model.LoadResult
import io.github.kiwiwhale.kiwi.lavalink.model.parseLoadResult
import io.github.kiwiwhale.kiwi.discord.music.LoopMode
import io.github.kiwiwhale.kiwi.lavalink.player.LavalinkPlayer
import io.github.kiwiwhale.kiwi.lavalink.player.Saved
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.time.Duration.Companion.seconds

class LavalinkTest {
    private val sent = ArrayList<String>()
    private val player = LavalinkPlayer("1") { sent += it.toString() }

    private fun track(name: String) = LavalinkTrack(name, name, "", 60.seconds, false, null, null, "http")

    private fun load(json: String) = parseLoadResult(Json.parseToJsonElement(json) as JsonObject)

    @Test
    fun readsEveryLoadType() {
        val track = """{"encoded":"abc","info":{"title":"Song","author":"Me","length":2000,"isStream":false,"uri":null,"sourceName":"http"}}"""
        val single = load("""{"loadType":"track","data":$track}""")
        assertTrue(single is LoadResult.Single && single.track.title == "Song" && single.track.length == 2.seconds)
        val playlist = load("""{"loadType":"playlist","data":{"info":{"name":"Mix"},"tracks":[$track]}}""")
        assertTrue(playlist is LoadResult.Playlist && playlist.name == "Mix" && playlist.first?.encoded == "abc")
        assertEquals("abc", load("""{"loadType":"search","data":[$track]}""").first?.encoded)
        assertEquals(LoadResult.Empty, load("""{"loadType":"empty","data":null}"""))
        assertEquals(LoadResult.Failed("broken"), load("""{"loadType":"error","data":{"message":"broken"}}"""))
    }

    @Test
    fun queuesAndAdvancesWhenTheServerSaysSo() = runBlocking {
        player.play(track("a"))
        player.play(track("b"))
        assertEquals(1, sent.size)
        assertTrue("\"encoded\":\"a\"" in sent.last())
        // Replaced or stopped tracks don't move the queue on.
        player.finished("a", mayStartNext = false, failure = null)
        assertEquals("a", player.current?.title)
        player.finished("a", mayStartNext = true, failure = null)
        assertEquals("b", player.current?.title)
        // A late report about a track that is already gone.
        player.finished("a", mayStartNext = true, failure = null)
        assertEquals("b", player.current?.title)
        player.finished("b", mayStartNext = true, failure = null)
        assertEquals(null, player.current)
        assertTrue("\"encoded\":null" in sent.last())
    }

    @Test
    fun sendsPauseSeekAndVolume() = runBlocking {
        player.pause()
        player.seek(5.seconds)
        player.setVolume(50)
        assertEquals(listOf("""{"paused":true}""", """{"position":5000}""", """{"volume":50}"""), sent)
    }

    @Test
    fun savedMusicComesBackAsItWas() {
        val tracks = listOf(track("a"), track("b").copy(uri = "https://example.com/b", isStream = true))
        val saved = Saved("500", tracks, 12.seconds, 60, true, LoopMode.entries.last(), "300", 1_000)
        assertEquals(saved, Saved.decode(saved.encode()))
        assertEquals(null, Saved.decode("something else"))
    }

    @Test
    fun restoresFromWhereItWas() = runBlocking {
        player.restore(listOf(track("a"), track("b")), 12.seconds, 60, false, LoopMode.entries.last())
        assertEquals("a", player.current?.title)
        assertEquals(listOf("b"), player.upcoming.map { it.title })
        assertTrue("\"position\":12000" in sent.last())
        assertEquals(60, player.volume)
    }
}

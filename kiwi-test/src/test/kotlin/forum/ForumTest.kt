package forum

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.action.can
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Post
import io.github.kiwiwhale.kiwi.discord.channel.ThreadChannel
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.test.KiwiTestBot
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.milliseconds

@KiwiApplication
class ForumBot

@Component
class Workshop {
    val seen = mutableListOf<String>()

    @Post("workshop")
    suspend fun posted(post: ThreadChannel) {
        seen += post.name
        if (post.forum()!!.openPosts(post.ownerId).size > 2) {
            post.send("Close one of your posts first.")
            post.close()
        }
    }

    @Command("solve", "Mark this post solved")
    suspend fun solve(context: CommandContext) {
        val post = context.thread()!!
        post.tag("Solved")
        context.reply("Done")
        post.close()
    }

    @Command("color", "Pick a color")
    suspend fun color(context: CommandContext) {
        val picked = context.choose("Color?", "Red", "Green")
        context.followUp { content = "Picked $picked" }
    }

    @Command("report", "Report something")
    suspend fun report(context: CommandContext) {
        val form = context.awaitModal("Report") { short("reason", "Reason") } ?: return
        form.reply("Got ${form.field("reason")}")
    }

    @Command("check", "Check my permissions")
    suspend fun check(context: CommandContext) = "${context.member!!.can(Permission.SEND_MESSAGES)}"
}

class ForumTest {
    private fun bot(block: suspend KiwiTestBot.() -> Unit) = kiwiTest<ForumBot>(block = block)

    private val guild = """{"id":"10","name":"Kiwi","owner_id":"1","channels":[
        {"id":"21","type":15,"name":"workshop","available_tags":[{"id":"7","name":"Solved","emoji_id":"99"}]},
        {"id":"22","type":0,"name":"general"}]}"""

    private fun thread(id: String, parent: String = "21", new: Boolean = true) =
        """{"id":"$id","guild_id":"10","parent_id":"$parent","type":11,"name":"post $id","owner_id":"40",
            "newly_created":$new}"""

    private fun KiwiTestBot.sent(method: String, path: String) =
        discord.calls.filter { it.method == method && it.path.substringBefore('?') == path }

    private suspend fun until(done: () -> Boolean) = withTimeout(5000.milliseconds) { while (!done()) delay(10.milliseconds) }

    @Test
    fun closesAThirdOpenPost() = bot {
        dispatch("GUILD_CREATE", guild)
        discord.stub("GET", "/threads/active", """{"threads":[${thread("31")},${thread("32")},${thread("33")}]}""")
        dispatch("THREAD_CREATE", thread("33"))
        until { sent("PATCH", "/channels/33").isNotEmpty() }
        assertEquals(1, sent("POST", "/channels/33/messages").size)
        assertEquals("""{"archived":true}""", sent("PATCH", "/channels/33").single().body)
    }

    @Test
    fun onlyNewPostsOfThatForumCount() = bot {
        dispatch("GUILD_CREATE", guild)
        dispatch("THREAD_CREATE", thread("34", new = false))
        dispatch("THREAD_CREATE", thread("35", parent = "22"))
        dispatch("THREAD_CREATE", thread("36"))
        val workshop = component<Workshop>()
        until { workshop.seen.isNotEmpty() }
        delay(100.milliseconds)
        assertEquals(listOf("post 36").toString(), workshop.seen.toString())
    }

    @Test
    fun tagsAndClosesFromACommand() = bot {
        dispatch("GUILD_CREATE", guild)
        dispatch("THREAD_CREATE", thread("300", new = false))
        discord.stub("GET", "/channels/300", thread("300"))
        slash("solve")
        val edits = sent("PATCH", "/channels/300").map { it.body }
        assertEquals("""{"applied_tags":["7"]}""", edits[0])
        assertEquals("""{"archived":true}""", edits[1])
    }

    @Test
    fun asksToChoose() = bot {
        coroutineScope {
            val run = async { slash("color") }
            val [_, green] = awaitComponents()
            click(green)
            run.await()
            until { discord.calls.any { "Picked Green" in it.body.orEmpty() } }
        }
    }

    @Test
    fun waitsForAModal() = bot {
        coroutineScope {
            val run = async { slash("report") }
            until { discord.calls.any { ":modal" in it.body.orEmpty() } }
            val id = Regex("kiwi:[^\"]*:modal").find(discord.calls.first { ":modal" in it.body.orEmpty() }.body!!)!!.value
            assertEquals("Got spam", submit(id, "reason" to "spam").content)
            run.await()
        }
    }

    @Test
    fun checksPermissions() = bot {
        dispatch("GUILD_CREATE", guild)
        assertTrue(slash("check", user = TestUser()).content != null)
    }
}

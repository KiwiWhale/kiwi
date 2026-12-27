package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.snowflakeAt
import io.github.kiwiwhale.kiwi.discord.message.KiwiDsl
import java.time.Instant

enum class SearchHas(internal val value: String) {
    LINK("link"), EMBED("embed"), FILE("file"), IMAGE("image"), VIDEO("video"), SOUND("sound"),
    STICKER("sticker"), POLL("poll"), FORWARD("snapshot"),
}

enum class SearchAuthor(internal val value: String) { USER("user"), BOT("bot"), WEBHOOK("webhook") }

enum class SearchSort(internal val value: String) { TIMESTAMP("timestamp"), RELEVANCE("relevance") }

/** What a message search looks for. Lists match any of their entries. */
@KiwiDsl
class MessageSearch {
    var content: String? = null
    val authors: MutableList<String> = ArrayList()
    val authorTypes: MutableSet<SearchAuthor> = LinkedHashSet()
    val channels: MutableList<String> = ArrayList()
    val mentions: MutableList<String> = ArrayList()
    val mentionedRoles: MutableList<String> = ArrayList()
    var mentionsEveryone: Boolean? = null
    val has: MutableSet<SearchHas> = LinkedHashSet()
    val linkHosts: MutableList<String> = ArrayList()
    val fileNames: MutableList<String> = ArrayList()
    val fileExtensions: MutableList<String> = ArrayList()
    var pinned: Boolean? = null
    var before: Instant? = null
    var after: Instant? = null
    var sort: SearchSort = SearchSort.TIMESTAMP

    /** Newest or most relevant first, unless this is set. */
    var ascending: Boolean = false
    var includeAgeRestricted: Boolean = false

    internal fun parameters(): List<Pair<String, Any?>> = buildList {
        add("content" to content)
        authors.forEach { add("author_id" to it) }
        authorTypes.forEach { add("author_type" to it.value) }
        channels.forEach { add("channel_id" to it) }
        mentions.forEach { add("mentions" to it) }
        mentionedRoles.forEach { add("mentions_role_id" to it) }
        add("mention_everyone" to mentionsEveryone)
        has.forEach { add("has" to it.value) }
        linkHosts.forEach { add("link_hostname" to it) }
        fileNames.forEach { add("attachment_filename" to it) }
        fileExtensions.forEach { add("attachment_extension" to it) }
        add("pinned" to pinned)
        add("max_id" to before?.let(::snowflakeAt))
        add("min_id" to after?.let(::snowflakeAt))
        add("sort_by" to sort.value)
        add("sort_order" to if (ascending) "asc" else "desc")
        if (includeAgeRestricted) add("include_nsfw" to true)
    }
}

/** One page of matches. [total] counts every match, and [indexing] means older messages are still being read. */
data class SearchResult(val total: Int, val messages: List<Message>, val indexing: Boolean)

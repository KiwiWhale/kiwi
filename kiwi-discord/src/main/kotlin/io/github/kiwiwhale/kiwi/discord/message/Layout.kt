package io.github.kiwiwhale.kiwi.discord.message

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.entity.ChannelType
import kotlinx.serialization.json.*

/**
 * What a message and a container can both hold. [text], [section], [gallery], [separator], [fileCard] and
 * [collapsible] are Components V2: a message using them cannot also have `content` or embeds.
 */
@KiwiDsl
abstract class LayoutBuilder internal constructor() {
    internal val components = ArrayList<JsonObject>()
    internal var layout = false

    fun row(block: RowBuilder.() -> Unit) {
        val row = RowBuilder().apply(block).components
        if (row.size !in 1..5) throw KiwiException("A row needs 1 to 5 buttons")
        // Overflow menus exist only among Components V2.
        if (row.any(::isOverflow)) layout = true
        addRow(row)
    }

    fun stringSelect(
        id: String, placeholder: String? = null, min: Int = 1, max: Int = 1, block: SelectBuilder.() -> Unit,
    ) = addRow(listOf(selectJson(3, id, placeholder, min, max, SelectBuilder().apply(block).build())))

    fun userSelect(id: String, placeholder: String? = null, min: Int = 1, max: Int = 1) =
        addRow(listOf(selectJson(5, id, placeholder, min, max, null)))

    fun roleSelect(id: String, placeholder: String? = null, min: Int = 1, max: Int = 1) =
        addRow(listOf(selectJson(6, id, placeholder, min, max, null)))

    fun mentionableSelect(id: String, placeholder: String? = null, min: Int = 1, max: Int = 1) =
        addRow(listOf(selectJson(7, id, placeholder, min, max, null)))

    fun channelSelect(
        id: String, placeholder: String? = null, min: Int = 1, max: Int = 1, types: List<ChannelType> = emptyList(),
    ) = addRow(listOf(selectJson(8, id, placeholder, min, max, null, types)))

    /** A block of Markdown. */
    fun text(markdown: String) = addLayout(textJson(markdown))

    /**
     * Up to three texts with something beside them: a [thumbnail] image URL,
     * or one button, link or overflow menu declared in [accessory].
     */
    fun section(vararg texts: String, thumbnail: String? = null, accessory: (RowBuilder.() -> Unit)? = null) =
        addSection(texts, thumbnail, null, accessory)

    /** A section with a thumbnail of the size asked for. */
    fun section(vararg texts: String, thumbnail: String, thumbnailSize: ThumbnailSize) =
        addSection(texts, thumbnail, thumbnailSize, null)

    private fun addSection(
        texts: Array<out String>, thumbnail: String?, thumbnailSize: ThumbnailSize?,
        accessory: (RowBuilder.() -> Unit)?,
    ) {
        if (texts.size !in 1..3) throw KiwiException("A section needs 1 to 3 texts")
        val buttons = accessory?.let { RowBuilder().apply(it).components }.orEmpty()
        if (buttons.size + (if (thumbnail != null) 1 else 0) != 1) {
            throw KiwiException("A section needs a thumbnail or exactly one button")
        }
        addLayout(buildJsonObject {
            put("type", 9)
            putJsonArray("components") { texts.forEach { add(textJson(it)) } }
            put("accessory", buttons.singleOrNull() ?: buildJsonObject {
                put("type", 11)
                thumbnailSize?.let { put("size", it.value) }
                putJsonObject("media") { put("url", thumbnail) }
            })
        })
    }

    /** One to ten images. Use `attachment://name` for a file sent with the message. */
    fun gallery(vararg urls: String) {
        if (urls.size !in 1..10) throw KiwiException("A gallery needs 1 to 10 images")
        addLayout(buildJsonObject {
            put("type", 12)
            putJsonArray("items") { urls.forEach { url -> addJsonObject { putJsonObject("media") { put("url", url) } } } }
        })
    }

    fun separator(divider: Boolean = true, large: Boolean = false) = addLayout(buildJsonObject {
        put("type", 14)
        put("divider", divider)
        put("spacing", if (large) 2 else 1)
    })

    /** Shows a file added with `file(...)`. */
    fun fileCard(name: String) = addLayout(buildJsonObject {
        put("type", 13)
        putJsonObject("file") { put("url", "attachment://$name") }
    })

    /** Sections that open and close in place, without asking the bot. 1 to 10 items. */
    fun collapsible(block: CollapsibleBuilder.() -> Unit) {
        if (this is CollapsibleItemBuilder) throw KiwiException("A collapsible can't be inside another")
        val items = CollapsibleBuilder().apply(block).items
        if (items.size !in 1..10) throw KiwiException("A collapsible needs 1 to 10 items")
        addLayout(buildJsonObject {
            put("type", 24)
            put("items", buildJsonArray { items.forEach { add(it) } })
        })
    }

    private fun addRow(children: List<JsonObject>) {
        components += buildJsonObject {
            put("type", 1)
            put("components", buildJsonArray { children.forEach { add(it) } })
        }
    }

    internal fun addLayout(component: JsonObject) {
        layout = true
        components += component
    }

    private fun textJson(markdown: String) = buildJsonObject {
        put("type", 10)
        put("content", limit(markdown, MAX_TEXT, "Text"))
    }
}

class ContainerBuilder internal constructor() : LayoutBuilder()

/** What one item of a collapsible holds: rows, sections, texts, galleries, files and separators. */
class CollapsibleItemBuilder internal constructor() : LayoutBuilder()

@KiwiDsl
class CollapsibleBuilder internal constructor() {
    internal val items = ArrayList<JsonObject>()

    fun item(label: String, description: String? = null, expanded: Boolean = false, block: CollapsibleItemBuilder.() -> Unit) {
        val content = CollapsibleItemBuilder().apply(block).components
        if (content.isEmpty()) throw KiwiException("The item '$label' is empty")
        items += buildJsonObject {
            put("label", limit(label, 100, "Item label"))
            description?.let { put("description", limit(it, 100, "Item description")) }
            put("expanded", expanded)
            put("components", buildJsonArray { content.forEach { add(it) } })
        }
    }
}

enum class ThumbnailSize(internal val value: Int) {
    /** Large, and smaller on a narrow screen. This is what Discord does without a size. */
    LARGE_RESPONSIVE(0),
    LARGE(1),
    MEDIUM_RESPONSIVE(2),
    MEDIUM(3),
    SMALL(4),
}

private fun isOverflow(component: JsonObject) = (component["type"] as? JsonPrimitive)?.intOrNull == 25

internal fun JsonObject.nested(): Sequence<JsonObject> = sequence {
    yield(this@nested)
    (this@nested["components"] as? JsonArray)?.forEach { yieldAll((it as JsonObject).nested()) }
    // The groups of a menu and the items of a collapsible don't count, what they hold does.
    val holders = this@nested["groups"] ?: this@nested["items"].takeIf { (this@nested["type"] as? JsonPrimitive)?.intOrNull == 24 }
    (holders as? JsonArray)?.forEach { holder ->
        ((holder as JsonObject)["components"] as? JsonArray)?.forEach { yieldAll((it as JsonObject).nested()) }
    }
    (this@nested["accessory"] as? JsonObject)?.let { yield(it) }
}

package io.github.kiwiwhale.kiwi.discord.emoji

import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.entity.Emoji
import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.coroutines.CancellationException
import java.io.File
import java.net.JarURLConnection

private val IMAGES = setOf("png", "jpg", "jpeg", "gif", "webp")
private val NAME = Regex("[A-Za-z0-9_]{2,32}")

/**
 * The bot's own emojis. Every image in `resources/emojis` is uploaded at startup under its file name,
 * once: to change a picture, give the file a new name.
 */
class Emojis internal constructor() {
    private val log = Log("kiwi.emojis")

    @Volatile
    private var known = emptyMap<String, Emoji>()

    operator fun get(name: String): Emoji? = known[name]

    /** What buttons, menus and message texts take, or null when there is no such emoji. */
    fun of(name: String): String? = known[name]?.format

    internal suspend fun sync(client: DiscordClient, loader: ClassLoader, upload: Boolean) {
        val files = images(loader)
        if (files.isEmpty()) return
        try {
            val found = client.applicationEmojis().associateBy { it.name }.toMutableMap()
            for ((name, bytes) in files) {
                if (name in found || !upload) continue
                found[name] = client.createApplicationEmoji(name, bytes())
                log.info("Uploaded the emoji $name")
            }
            known = found
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.warn("Could not set up the emojis: ${e.message}")
        }
    }

    private fun images(loader: ClassLoader): Map<String, () -> ByteArray> {
        val found = sortedMapOf<String, () -> ByteArray>()
        fun add(path: String, read: () -> ByteArray) {
            val file = path.substringAfterLast('/')
            if (file.substringAfterLast('.', "").lowercase() !in IMAGES) return
            val name = file.substringBeforeLast('.')
            if (NAME.matches(name)) found[name] = read
            else log.warn("emojis/$file is skipped: a name is 2 to 32 letters, digits or _")
        }
        for (url in loader.getResources("emojis")) {
            when (url.protocol) {
                "file" -> File(url.toURI()).listFiles().orEmpty().forEach { add(it.name, it::readBytes) }
                "jar" -> {
                    val jar = (url.openConnection() as JarURLConnection).jarFile
                    jar.entries().asSequence()
                        .filter { !it.isDirectory && it.name.startsWith("emojis/") && it.name.count { c -> c == '/' } == 1 }
                        .forEach { entry -> add(entry.name) { jar.getInputStream(entry).use { it.readBytes() } } }
                }
            }
        }
        return found
    }
}

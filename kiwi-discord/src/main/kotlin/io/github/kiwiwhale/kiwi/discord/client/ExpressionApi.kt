package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.discord.entity.Emoji
import io.github.kiwiwhale.kiwi.discord.entity.SoundboardSound
import io.github.kiwiwhale.kiwi.discord.entity.Sticker
import io.github.kiwiwhale.kiwi.discord.entity.StickerPack
import io.github.kiwiwhale.kiwi.discord.entity.parseEmoji
import io.github.kiwiwhale.kiwi.discord.entity.parseSound
import io.github.kiwiwhale.kiwi.discord.entity.parseSticker
import io.github.kiwiwhale.kiwi.discord.entity.parseStickerPack
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.message.Upload
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*
import java.util.*

/** Emojis, stickers and soundboard sounds. */
sealed interface ExpressionApi : DiscordApi {
    suspend fun emojis(guildId: String): List<Emoji> = list("/guilds/$guildId/emojis").map(::parseEmoji)

    /** [image] is PNG, JPEG, GIF or WebP, at most 256 KiB. */
    suspend fun createEmoji(guildId: String, name: String, image: ByteArray, reason: String? = null): Emoji =
        parseEmoji(obj("POST", "/guilds/$guildId/emojis", emojiBody(name, image), reason))

    suspend fun renameEmoji(guildId: String, emojiId: String, name: String, reason: String? = null) {
        call("PATCH", "/guilds/$guildId/emojis/$emojiId", buildJsonObject { put("name", name) }, reason)
    }

    suspend fun deleteEmoji(guildId: String, emojiId: String, reason: String? = null) {
        call("DELETE", "/guilds/$guildId/emojis/$emojiId", reason = reason)
    }

    /** Emojis that belong to the bot and work in every server. */
    suspend fun applicationEmojis(): List<Emoji> =
        get("/applications/$applicationId/emojis").objects("items").map(::parseEmoji)

    suspend fun createApplicationEmoji(name: String, image: ByteArray): Emoji =
        parseEmoji(obj("POST", "/applications/$applicationId/emojis", emojiBody(name, image)))

    suspend fun deleteApplicationEmoji(emojiId: String) {
        call("DELETE", "/applications/$applicationId/emojis/$emojiId")
    }

    suspend fun stickers(guildId: String): List<Sticker> = list("/guilds/$guildId/stickers").map(::parseSticker)

    suspend fun editSticker(
        guildId: String, stickerId: String, name: String? = null, description: String? = null, tags: String? = null,
        reason: String? = null,
    ) {
        call("PATCH", "/guilds/$guildId/stickers/$stickerId", buildJsonObject {
            name?.let { put("name", it) }
            description?.let { put("description", it) }
            tags?.let { put("tags", it) }
        }, reason)
    }

    suspend fun deleteSticker(guildId: String, stickerId: String, reason: String? = null) {
        call("DELETE", "/guilds/$guildId/stickers/$stickerId", reason = reason)
    }

    /** [file] is PNG, APNG, GIF or Lottie JSON, at most 512 KiB. [tags] is the emoji it is filed under. */
    suspend fun createSticker(
        guildId: String, name: String, tags: String, file: Upload, description: String = "", reason: String? = null,
    ): Sticker {
        val form = mapOf("name" to name, "description" to description, "tags" to tags)
        val reply = rest.request("POST", "/guilds/$guildId/stickers", files = listOf(file), reason = reason, form = form)
        return parseSticker(reply as? JsonObject ?: throw KiwiException("Discord returned no sticker"))
    }

    suspend fun defaultSounds(): List<SoundboardSound> = list("/soundboard-default-sounds").map(::parseSound)

    suspend fun sounds(guildId: String): List<SoundboardSound> =
        get("/guilds/$guildId/soundboard-sounds").objects("items").map(::parseSound)

    /** [audio] is MP3 or Ogg, at most 512 KiB and 5.2 seconds. */
    suspend fun createSound(
        guildId: String, name: String, audio: ByteArray, volume: Double = 1.0, emoji: String? = null,
        reason: String? = null,
    ): SoundboardSound = parseSound(obj("POST", "/guilds/$guildId/soundboard-sounds", buildJsonObject {
        put("name", name)
        put("sound", audioData(audio))
        put("volume", volume)
        emoji?.let { put("emoji_name", it) }
    }, reason))

    suspend fun editSound(
        guildId: String, soundId: String, name: String? = null, volume: Double? = null, reason: String? = null,
    ) {
        call("PATCH", "/guilds/$guildId/soundboard-sounds/$soundId", buildJsonObject {
            name?.let { put("name", it) }
            volume?.let { put("volume", it) }
        }, reason)
    }

    suspend fun deleteSound(guildId: String, soundId: String, reason: String? = null) {
        call("DELETE", "/guilds/$guildId/soundboard-sounds/$soundId", reason = reason)
    }

    /** Plays a sound in a voice channel the bot is connected to. */
    suspend fun playSound(channelId: String, sound: SoundboardSound) {
        call("POST", "/channels/$channelId/send-soundboard-sound", buildJsonObject {
            put("sound_id", sound.id)
            sound.guildId?.let { put("source_guild_id", it) }
        })
    }

    suspend fun emoji(guildId: String, emojiId: String): Emoji = parseEmoji(get("/guilds/$guildId/emojis/$emojiId"))

    suspend fun applicationEmoji(emojiId: String): Emoji =
        parseEmoji(get("/applications/$applicationId/emojis/$emojiId"))

    suspend fun renameApplicationEmoji(emojiId: String, name: String) {
        call("PATCH", "/applications/$applicationId/emojis/$emojiId", buildJsonObject { put("name", name) })
    }

    suspend fun sticker(stickerId: String): Sticker = parseSticker(get("/stickers/$stickerId"))

    suspend fun stickerPacks(): List<StickerPack> =
        get("/sticker-packs").objects("sticker_packs").map(::parseStickerPack)

    suspend fun sound(guildId: String, soundId: String): SoundboardSound =
        parseSound(get("/guilds/$guildId/soundboard-sounds/$soundId"))

    private fun emojiBody(name: String, image: ByteArray) = buildJsonObject {
        put("name", name)
        put("image", imageData(image))
    }

    private fun audioData(bytes: ByteArray): String {
        val ogg = bytes.size >= 4 && String(bytes, 0, 4, Charsets.US_ASCII) == "OggS"
        return "data:audio/${if (ogg) "ogg" else "mpeg"};base64," + Base64.getEncoder().encodeToString(bytes)
    }
}

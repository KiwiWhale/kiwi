package io.github.kiwiwhale.kiwi.discord.message

import io.github.kiwiwhale.kiwi.KiwiException

@DslMarker
annotation class KiwiDsl

/**
 * A color someone picked: a form field of this type is asked with Discord's color picker.
 * Give [rgb] wherever a number is wanted, such as an embed's color.
 */
data class Color(val rgb: Int) {
    init {
        if (rgb !in 0..Colors.WHITE) throw KiwiException("Not a color: $rgb. It goes from 0x000000 to 0xFFFFFF")
    }

    /** As `#9BD33F`. */
    override fun toString(): String = "#%06X".format(rgb)

    companion object {
        /** `"#9BD33F"`, `"#FC0"` or the number itself, `"10212159"`. */
        fun of(text: String): Color = Color(text.trim().toIntOrNull()?.takeUnless { text.trim().startsWith("#") } ?: Colors.hex(text))
    }
}

/** Embed and role colors. Any `0xRRGGBB` number works too. */
object Colors {
    const val KIWI = 0x9BD33F
    const val GREEN = 0x57F287
    const val RED = 0xED4245
    const val YELLOW = 0xFEE75C
    const val BLURPLE = 0x5865F2
    const val FUCHSIA = 0xEB459E
    const val ORANGE = 0xE67E22
    const val PURPLE = 0x9B59B6
    const val BLUE = 0x3498DB
    const val GREY = 0x95A5A6
    const val WHITE = 0xFFFFFF
    const val DARK = 0x2B2D31

    /** `"#9BD33F"`, `"9BD33F"` or the short `"#FC0"`. */
    fun hex(code: String): Int {
        val digits = code.trim().removePrefix("#")
        val full = if (digits.length == 3) digits.map { "$it$it" }.joinToString("") else digits
        if (full.length != 6 || full.any { it.digitToIntOrNull(16) == null }) {
            throw KiwiException("Not a color: '$code'. Write it like #9BD33F")
        }
        return full.toInt(16)
    }

    /** Each from 0 to 255. */
    fun rgb(red: Int, green: Int, blue: Int): Int {
        if (listOf(red, green, blue).any { it !in 0..255 }) {
            throw KiwiException("Not a color: rgb($red, $green, $blue). Each goes from 0 to 255")
        }
        return (red shl 16) or (green shl 8) or blue
    }
}

enum class ButtonStyle(internal val value: Int) { PRIMARY(1), SECONDARY(2), SUCCESS(3), DANGER(4) }

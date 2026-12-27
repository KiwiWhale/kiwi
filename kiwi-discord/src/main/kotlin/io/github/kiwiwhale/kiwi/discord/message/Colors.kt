package io.github.kiwiwhale.kiwi.discord.message

import kotlinx.serialization.json.*

@DslMarker
annotation class KiwiDsl

object Colors {
    const val KIWI = 0x9BD33F
    const val GREEN = 0x57F287
    const val RED = 0xED4245
    const val YELLOW = 0xFEE75C
    const val BLURPLE = 0x5865F2
}

enum class ButtonStyle(internal val value: Int) { PRIMARY(1), SECONDARY(2), SUCCESS(3), DANGER(4) }

package io.github.kiwiwhale.kiwi.discord.message

import io.github.kiwiwhale.kiwi.KiwiException

private const val FENCE = "```"

/**
 * Cuts [text] into pieces that fit in a message, at a line or word break where it can. A code block
 * that is cut is closed and opened again. Text added to the end never changes the earlier pieces.
 */
fun splitMessage(text: String, limit: Int = 2000): List<String> {
    if (limit < 100) throw KiwiException("The limit must be at least 100")
    val pieces = ArrayList<String>()
    var rest = text
    var opening = ""
    while (opening.length + rest.length > limit) {
        // Room for the fence that may have to close this piece.
        val room = limit - opening.length - FENCE.length - 1
        var cut = rest.lastIndexOf('\n', room).takeIf { it > room / 2 }
            ?: rest.lastIndexOf(' ', room).takeIf { it > room / 2 }
            ?: room
        if (rest[cut - 1].isHighSurrogate()) cut--
        var piece = opening + rest.substring(0, cut)
        rest = rest.substring(cut).removePrefix("\n").let { if (it.startsWith(' ')) it.drop(1) else it }
        val fences = piece.lines().filter { it.trimStart().startsWith(FENCE) }
        opening = if (fences.size % 2 == 0) "" else {
            piece += "\n$FENCE"
            fences.last().trim().take(20) + "\n"
        }
        pieces += piece
    }
    if (rest.isNotEmpty() || pieces.isEmpty()) pieces += opening + rest
    return pieces
}

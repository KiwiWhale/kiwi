package io.github.kiwiwhale.kiwi.discord.message

import java.time.Instant

enum class TimestampStyle(internal val code: Char) {
    SHORT_TIME('t'), LONG_TIME('T'), SHORT_DATE('d'), LONG_DATE('D'),
    SHORT_DATE_TIME('f'), LONG_DATE_TIME('F'), RELATIVE('R'),
}

object Markdown {
    fun bold(text: String) = "**$text**"
    fun italic(text: String) = "*$text*"
    fun underline(text: String) = "__${text}__"
    fun strikethrough(text: String) = "~~$text~~"
    fun spoiler(text: String) = "||$text||"
    fun code(text: String) = "`${text.replace("`", "ˋ")}`"
    fun codeBlock(text: String, language: String = "") =
        "```$language\n${text.replace("```", "`\u200b``")}\n```"
    fun quote(text: String) = text.lines().joinToString("\n") { "> $it" }
    fun heading(text: String, level: Int = 1) = "${"#".repeat(level.coerceIn(1, 3))} $text"
    fun list(vararg items: String) = items.joinToString("\n") { "- $it" }
    fun link(label: String, url: String) = "[$label]($url)"
    fun user(id: String) = "<@$id>"
    fun role(id: String) = "<@&$id>"
    fun channel(id: String) = "<#$id>"
    fun timestamp(instant: Instant, style: TimestampStyle = TimestampStyle.SHORT_DATE_TIME) =
        "<t:${instant.epochSecond}:${style.code}>"

    /** Escapes user input so that it is shown literally. */
    fun escape(text: String) = text.replace(Regex("""([\\*_~`|>#\[\]()<-])"""), """\\$1""")
}

package io.github.kiwiwhale.kiwi.discord.interaction

import io.github.kiwiwhale.kiwi.KiwiException

/** Custom id patterns such as "poll:{id}:{choice}". */
internal class IdPattern(val source: String) {
    private val placeholder = Regex("\\{([A-Za-z_][A-Za-z0-9_]*)}")
    val names: List<String> = placeholder.findAll(source).map { it.groupValues[1] }.toList()
    val literalLength: Int = source.replace(placeholder, "").length

    private val regex: Regex = run {
        val literals = source.split(placeholder)
        Regex(literals.joinToString("([^:]*)") { if (it.isEmpty()) "" else Regex.escape(it) })
    }

    init {
        if (source.isBlank()) throw KiwiException("A custom id must not be blank")
        if (names.toSet().size != names.size) throw KiwiException("Duplicate placeholder in '$source'")
    }

    fun match(id: String): Map<String, String>? =
        regex.matchEntire(id)?.let { match -> names.zip(match.groupValues.drop(1)).toMap() }
}

internal class Routes<T>(private val kind: String) {
    private val routes = ArrayList<Pair<IdPattern, T>>()

    val values: List<T> get() = routes.map { it.second }

    fun add(id: String, value: T) {
        if (routes.any { it.first.source == id }) throw KiwiException("$kind '$id' is declared more than once")
        routes.add(IdPattern(id) to value)
        routes.sortByDescending { it.first.literalLength }
    }

    fun find(id: String): Pair<T, Map<String, String>>? =
        routes.firstNotNullOfOrNull { (pattern, value) -> pattern.match(id)?.let { value to it } }
}

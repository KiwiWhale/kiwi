package io.github.kiwiwhale.kiwi.discord.entity

/** The value of an option that accepts a user or a role. Exactly one of the two is set. */
data class Mentionable(val user: User?, val role: Role?) {
    val id: String get() = user?.id ?: role!!.id
    val mention: String get() = if (role != null) "<@&$id>" else "<@$id>"
}

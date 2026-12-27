package io.github.kiwiwhale.kiwi.discord.bot

enum class ActivityType(internal val code: Int) { PLAYING(0), LISTENING(2), WATCHING(3), CUSTOM(4), COMPETING(5) }

enum class Status(internal val value: String) { ONLINE("online"), IDLE("idle"), DO_NOT_DISTURB("dnd"), INVISIBLE("invisible") }

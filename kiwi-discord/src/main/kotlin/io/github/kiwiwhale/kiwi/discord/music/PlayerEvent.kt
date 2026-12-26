package io.github.kiwiwhale.kiwi.discord.music

/** What a music player did, in order. */
sealed interface PlayerEvent<out T> {
    data class Started<T>(val track: T) : PlayerEvent<T>

    /** Finished, was skipped or was stopped. */
    data class Ended<T>(val track: T) : PlayerEvent<T>
    data class Failed<T>(val track: T, val message: String) : PlayerEvent<T>
    data object QueueEnded : PlayerEvent<Nothing>
}

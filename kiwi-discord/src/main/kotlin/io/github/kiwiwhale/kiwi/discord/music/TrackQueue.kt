package io.github.kiwiwhale.kiwi.discord.music

/** What happens when a track ends. */
enum class LoopMode { OFF, TRACK, QUEUE }

/** The playing track and the ones behind it. Safe to use from several coroutines. */
class TrackQueue<T : Any> {
    private val waiting = ArrayDeque<T>()

    @get:Synchronized
    var current: T? = null
        private set

    @get:Synchronized
    @set:Synchronized
    var loop: LoopMode = LoopMode.OFF

    @get:Synchronized
    val upcoming: List<T> get() = waiting.toList()

    @Synchronized
    fun add(track: T) {
        waiting.addLast(track)
    }

    /** Puts [track] right after the current one. */
    @Synchronized
    fun addNext(track: T) {
        waiting.addFirst(track)
    }

    /**
     * Moves on and returns what to play, or null when nothing is left.
     * With [skipped], the current track is not repeated even in [LoopMode.TRACK].
     */
    @Synchronized
    fun advance(skipped: Boolean = false): T? {
        val previous = current
        if (previous != null) {
            if (loop == LoopMode.TRACK && !skipped) return previous
            if (loop == LoopMode.QUEUE) waiting.addLast(previous)
        }
        current = waiting.removeFirstOrNull()
        return current
    }

    /** Drops the current track without repeating it, for one that failed. */
    @Synchronized
    fun discard() {
        current = null
    }

    @Synchronized
    fun shuffle() = waiting.shuffle()

    /** Removes the track at [index] of [upcoming], or returns null. */
    @Synchronized
    fun remove(index: Int): T? = if (index in waiting.indices) waiting.removeAt(index) else null

    @Synchronized
    fun move(from: Int, to: Int): Boolean {
        if (from !in waiting.indices || to !in waiting.indices) return false
        waiting.add(to, waiting.removeAt(from))
        return true
    }

    @Synchronized
    fun clear() {
        waiting.clear()
        current = null
    }
}

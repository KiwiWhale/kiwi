package io.github.kiwiwhale.kiwi.lavalink

class LavalinkConfig {
    /** Such as `http://localhost:2333`. */
    var url: String = "http://localhost:2333"
    var password: String? = null

    /** Plays on after a restart, where people are still listening. Also `kiwi.lavalink.restore`. */
    var restore: Boolean = false
}

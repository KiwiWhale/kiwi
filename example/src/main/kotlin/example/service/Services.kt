package example.service

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Config

@Config("game")
data class GameConfig(val maxSides: Int = 100)

interface Greeter {
    fun greet(name: String): String
}

@Component
class FriendlyGreeter : Greeter {
    override fun greet(name: String) = "Hello, $name!"
}

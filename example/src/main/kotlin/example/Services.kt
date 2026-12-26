package example

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.Config

@Config("game")
data class GameConfig(val maxSides: Int = 100)

interface Greeter {
    fun greet(name: String): String
}

@Component
class FriendlyGreeter : Greeter {
    override fun greet(name: String) = "Hello, $name!"
}

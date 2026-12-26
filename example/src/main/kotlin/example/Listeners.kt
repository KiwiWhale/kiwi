package example

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.Every
import io.github.kiwiwhale.kiwi.Log
import io.github.kiwiwhale.kiwi.OnStop
import io.github.kiwiwhale.kiwi.discord.Ready
import io.github.kiwiwhale.kiwi.discord.Subscribe

@Component
class Listeners {
    private val log = Log("example")

    @Subscribe
    fun ready(event: Ready) = log.info("Logged in as ${event.user.username}")

    @Every("1h", initialDelay = "1h")
    fun heartbeat() = log.info("Still running")

    @OnStop
    fun goodbye() = log.info("Bye")
}

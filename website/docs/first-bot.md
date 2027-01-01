# Your first bot

From an empty folder to a bot with a command, a button and something it remembers. About fifteen minutes.

## 1. Make the bot account

1. Open the [Discord Developer Portal](https://discord.com/developers/applications) and press **New Application**.
2. Under **Bot**, press **Reset Token** and copy the token. It is the bot's password: never post or commit it.
3. Under **General Information**, copy the **Application ID**.
4. Open this address with your id in it, and pick your server:

```text
https://discord.com/oauth2/authorize?client_id=YOUR_APPLICATION_ID&scope=bot+applications.commands
```

## 2. Get the project

You need JDK 21 or newer. The repository has a ready project in `template`.

```bash
git clone --depth 1 https://github.com/KiwiWhale/kiwi
cp -r kiwi/template my-bot
cd my-bot
```

Create a file named `.env` next to `build.gradle.kts`. To copy a server id, turn on **Developer Mode** in Discord
under **Advanced**, then right-click the server.

```bash title=".env"
DISCORD_TOKEN=YOUR_TOKEN
DISCORD_DEV_GUILD=YOUR_SERVER_ID
```

## 3. Add a command

```kotlin title="src/main/kotlin/mybot/Hello.kt"
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Command

@Component
class Hello {
    @Command("hi", "Say hello")
    fun hi(name: String = "there") = "Hello, $name!"
}
```

```bash
./gradlew run
```

Type `/hi` in your server. **In Discord** the bot answers `Hello, there!`, and `name` shows up as an option you may fill in.

## 4. Add a button that remembers

```kotlin title="src/main/kotlin/mybot/Counter.kt"
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.store.Store

@Component
class Counter(private val store: Store) {
    @Command("counter", "A number everyone can raise")
    fun counter() = view(store.getLong("counter"))

    @Button("counter:add")
    suspend fun add(context: ComponentContext) {
        context.updateOrReply(view(store.increment("counter")))
    }

    private fun view(count: Long) = message {
        content = "Pressed $count times."
        row { button("counter:add", "+1") }
    }
}
```

Stop the bot and run it again. `/counter` shows a button, each press changes the number, and the number is still
there after a restart: `Store` keeps it in `data/store.properties`.

## 5. Test it without Discord

```kotlin title="src/test/kotlin/mybot/CounterTest.kt"
package mybot

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.test.kiwiTest

class CounterTest {
    @Test
    fun `counts presses`() = kiwiTest<MyBot>(mapOf("kiwi.store" to "build/test-store.properties-${System.nanoTime()}")) {
        click("counter:add")
        assertEquals("Pressed 2 times.", click("counter:add").content)
    }
}
```

```bash
./gradlew test
```

## Where to next

[Recipes](recipes.md) to copy, [How kiwi works](concepts.md) to understand, or
[Troubleshooting](troubleshooting.md) if something did not answer.

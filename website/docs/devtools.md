# Restart on change

Stop pressing stop and run. With `kiwi-devtools`, building your code restarts the bot by itself.

```kotlin title="build.gradle.kts"
runtimeOnly("io.github.kiwiwhale.kiwi:kiwi-devtools:3.2.0")
```

Start the bot, then build: in the IDE with ⌘F9 or Ctrl+F9, or by leaving `./gradlew -t classes` running in another
terminal. The bot stops, and the new classes start in the same process.

- A change that keeps the bot from starting is reported, and the next one is waited for.
- It does nothing when run from a jar.
- `kiwi.devtools=false` turns it off.

To see events, requests and interactions while you work, set `kiwi.debug=true`.

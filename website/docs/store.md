# Saving data

`Store` keeps small things that must survive a restart: points, a channel someone picked, a counter. It is a key
and a value, with nothing to set up. For rows you search and join, use a [database](exposed) instead.

```kotlin
@Component
class Points(private val store: Store) {
    @Command("work", "Earn points")
    fun work(context: CommandContext) = "Total: ${store.increment("points.${context.user.id}", 10)}"
}
```

`Store` has `get`, `set`, `remove`, `getInt`, `getLong`, `getBoolean`, `increment`, `update` and `keys(prefix)`.
It is saved to `data/store.properties`; change that with `kiwi.store`. Keep the folder out of git and back it up.

Every change rewrites the file and only one process may use it. Tests use a store in memory.

## Saving an object

`save` and `load` keep a data class under one key.

```kotlin
data class Party(val channelId: String, val members: List<String> = emptyList())

store.save("party.$guildId", Party(channelId, listOf(userId)))
val party = store.load<Party>("party.$guildId")   // null when nothing was saved
```

Import them from `io.github.kiwiwhale.kiwi.store`. Properties can be text, numbers, booleans, durations, enums and
lists of these. A property you add later gets its default when old data is read. For values per server with
defaults, [server settings](settings) does this for you.

## In a database

With the [database module](database), one line moves the store into a table named `kiwi_store`:

```properties title="kiwi.properties"
database.url=jdbc:sqlite:data/kiwi.db
kiwi.store=database
```

Your code stays the same, and panels, tasks, settings and remembered forms move with it. The first time, what
`data/store.properties` held is copied over.

- A row is written for each change, and processes that share the database see each other's values.
- `increment` and `update` are one step inside a process, not across processes.
- A call waits for the database, so keep it close to the bot.

For another kind of storage, implement `StoreBackend` and `StoreProvider`, list the provider in
`META-INF/services/io.github.kiwiwhale.kiwi.store.StoreProvider`, and set `kiwi.store` to its name.

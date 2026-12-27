# Saving data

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

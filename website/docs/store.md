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

Every change rewrites the file and only one process may use it. For large or busy data, add a database library and
wrap it in a component. Tests use a store in memory.

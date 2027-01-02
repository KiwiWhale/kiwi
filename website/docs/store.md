# Saving data

[Saving data](#store) · [Server settings](#settings) · [Database with SQL](#database)

## Saving data {#store}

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

### Saving an object

`save` and `load` keep a data class under one key.

```kotlin
data class Party(val channelId: String, val members: List<String> = emptyList())

store.save("party.$guildId", Party(channelId, listOf(userId)))
val party = store.load<Party>("party.$guildId")   // null when nothing was saved
```

Import them from `io.github.kiwiwhale.kiwi.store`. Properties can be text, numbers, booleans, durations, enums and
lists of these. A property you add later gets its default when old data is read. For values per server with
defaults, [server settings](store.md#settings) does this for you.

### In a database

With the [database module](store.md#database), one line moves the store into a table named `kiwi_store`:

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

## Server settings {#settings}

Values that differ from server to server: a welcome text, a log channel, a switch for a feature. Describe them as
a data class with a default for every property, and kiwi loads and saves the copy of the server you are in.

```kotlin
data class WelcomeSettings(val message: String = "Welcome!", val channel: String? = null)

@Component
class Welcome {
    @Command("welcome", "Show the welcome message")
    fun show(context: CommandContext) = context.settings<WelcomeSettings>().message

    @GuildOnly
    @RequirePermission(Permission.MANAGE_GUILD)
    @Command("set-welcome", "Change the welcome message")
    fun set(context: CommandContext, message: String): String {
        context.updateSettings<WelcomeSettings> { it.copy(message = message) }
        return "Saved."
    }
}
```

- `settings` returns the defaults until something is saved, and in direct messages.
- `updateSettings` reads, changes and saves in one step. It needs a server.
- Outside a handler, inject `GuildSettings` and call `get`, `update` or `reset` with the server id.
- Properties can be `String`, `Int`, `Long`, `Double`, `Boolean`, `Duration`, enums, and a `List` or `Set` of these.

Settings are kept in the [Store](store.md). For a lot of data, or data you search through, use a
[database](exposed.md).

### Edit them in a form

`editSettings` opens a modal filled with what is saved, and saves what comes back. No command for each value.

```kotlin
@GuildOnly
@RequirePermission(Permission.MANAGE_GUILD)
@Command("setup", "Change the settings")
suspend fun setup(context: CommandContext) {
    context.editSettings<WelcomeSettings>("Welcome") ?: return
    context.reply("Saved.", ephemeral = true)
}
```

It follows the rules of [forms](components.md#forms): up to 25 properties, and it has to be the first response. An input left
empty goes back to the default. A comma separates the values of a list, so a value can't contain one.

## Database with SQL {#database}

Run your own SQL from coroutines. `kiwi-data` is a thin layer over JDBC with transactions and migrations. If you
prefer tables as Kotlin objects, see [Exposed](exposed).

### Setup

Add the module and the driver of your database.

```kotlin
dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-data:3.3.1")
    runtimeOnly("org.xerial:sqlite-jdbc:3.53.2.1")
}
```

`kiwi.properties`

```properties
database.url=jdbc:sqlite:data/bot.db
# database.user=
# database.password=
# database.poolSize=
```

Then inject `Database` into any component.

```kotlin
@Component
class Notes(private val database: Database) {
    @Ephemeral
    @Command("note", "Save a note")
    suspend fun note(context: CommandContext, text: String): String {
        database.execute("INSERT INTO notes (user_id, text) VALUES (?, ?)", context.user.id, text)
        val count = database.queryOne("SELECT COUNT(*) AS n FROM notes WHERE user_id = ?", context.user.id) { it.int("n") }
        return "Saved. You have $count notes."
    }
}
```

Always pass values as arguments for the `?` marks. Never build SQL by joining in what a user typed.

### Transactions

`transaction` commits when the block returns and rolls back when it throws.

```kotlin
@Component
class Bank(private val database: Database) {
    suspend fun pay(from: String, to: String, amount: Int) = database.transaction {
        val changed = execute("UPDATE wallet SET coins = coins - ? WHERE user_id = ? AND coins >= ?", amount, from, amount)
        check(changed == 1) { "Not enough coins" }
        execute("UPDATE wallet SET coins = coins + ? WHERE user_id = ?", amount, to)
    }
}
```

### Migrations

Files in `src/main/resources/db/migration` run once, in version order, when the bot starts.

```text
V1__create_notes.sql
V2__add_index.sql
```

The versions that ran are kept in the `kiwi_migrations` table. Trigger bodies are not supported.

# Database with SQL

Run your own SQL from coroutines. `kiwi-data` is a thin layer over JDBC with transactions and migrations. If you
prefer tables as Kotlin objects, see [Exposed](exposed).

## Setup

Add the module and the driver of your database.

```kotlin
dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-data:3.2.0")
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

## Transactions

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

## Migrations

Files in `src/main/resources/db/migration` run once, in version order, when the bot starts.

```text
V1__create_notes.sql
V2__add_index.sql
```

The versions that ran are kept in the `kiwi_migrations` table. Trigger bodies are not supported.

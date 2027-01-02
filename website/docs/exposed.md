# Database with Exposed

Keep data in SQLite, PostgreSQL, MySQL, MariaDB or H2, with tables written as Kotlin objects.
[Exposed](https://github.com/JetBrains/Exposed) is JetBrains' database library; `kiwi-exposed` connects it, creates
the tables and gives you ready-made ones for servers and members. Both the DSL and the DAO work.

Add the module with the driver of your database.

```kotlin
dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-exposed:3.3.1")
    runtimeOnly("org.xerial:sqlite-jdbc:3.53.2.1")
}
```

| `DatabaseType` | Driver |
|---|---|
| `SQLITE` | `org.xerial:sqlite-jdbc:3.53.2.1` |
| `POSTGRESQL` | `org.postgresql:postgresql:42.7.14` |
| `MYSQL` | `com.mysql:mysql-connector-j:9.7.0` |
| `MARIADB` | `org.mariadb.jdbc:mariadb-java-client:4.0.0` |
| `H2` | `com.h2database:h2:2.5.252` |

## Connect

In `kiwi.properties`:

```properties
database.type=postgresql
database.host=localhost
database.name=mybot
database.user=mybot
# better as the DATABASE_PASSWORD environment variable
database.password=
# database.port=5432
# database.poolSize=10
```

SQLite only needs `database.type=sqlite`. Its file is `data/kiwi.db` unless `database.name` says otherwise.
`database.url` with a full JDBC address works as well.

Or connect in code:

```kotlin
@Component
class Databases {
    @Bean
    fun database(): ExposedDatabase = ExposedDatabase.connect(
        DatabaseType.MARIADB, name = "mybot", user = "mybot", password = System.getenv("DB_PASSWORD"),
    ) {
        connectionTimeout = 10_000 // any HikariCP option
    }
}
```

## Automatic tables

Put `@Table` on an `object` and the bot creates the table at startup if it is missing. Tables referenced by a
foreign key are created first.

```kotlin
import io.github.kiwiwhale.kiwi.exposed.table.ExposedTable
import io.github.kiwiwhale.kiwi.exposed.annotation.Table

@Table
object Guilds : SnowflakeTable("guilds")

@Table
object Logs : ExposedTable("logs") {
    val text = varchar("text", 200)
}
```

In a file that imports `@Table`, the name `Table` means the annotation. Write Exposed's `Table` class as
`ExposedTable`. Importing `org.jetbrains.exposed.v1.core.Table` as well does not compile.

- The object must be in your application's package or below it. `@Profile` works on it too.
- Only missing tables are made. Columns are not added to or changed in existing ones.
- `database.createTables=false` turns it off.
- Without a database configured, the start fails.

## DSL

```kotlin
@Table
object Notes : ExposedTable("notes") {
    val id = integer("id").autoIncrement()
    val userId = snowflake("user_id")
    val text = varchar("text", 200)

    override val primaryKey = PrimaryKey(id)
}

@Component
class NoteCommands(private val database: ExposedDatabase) {
    @Command("note", "Save a note")
    suspend fun note(context: CommandContext, text: String): String {
        val count = database.transaction {
            Notes.insert {
                it[userId] = context.user.id
                it[Notes.text] = text
            }
            Notes.selectAll().where { Notes.userId eq context.user.id }.count()
        }
        return "Saved. You have $count notes."
    }
}
```

## DAO

kiwi adds tables and entities for what bots usually save.

| Table | Entity | One row per | Columns it brings |
|---|---|---|---|
| `TimestampedTable` | `TimestampedEntity` | anything | `id`, `createdAt`, `updatedAt` |
| `SnowflakeTable` | `SnowflakeEntity` | server, user or channel | the Discord id as `id`, `createdAt`, `updatedAt` |
| `MemberTable` | `MemberEntity` | member of a server | `guildId`, `userId`, `createdAt`, `updatedAt` |

```kotlin
@Table
object Wallets : MemberTable("wallets") {
    val coins = integer("coins").default(0)
}

class Wallet(id: EntityID<Long>) : MemberEntity(id, Wallets) {
    var coins by Wallets.coins

    companion object : MemberEntityClass<Wallet>(Wallets)
}

@Component
class Coins(private val database: ExposedDatabase) {
    @GuildOnly
    @Command("work", "Earn coins")
    suspend fun work(context: CommandContext): String {
        val coins = database.transaction {
            val wallet = Wallet.getOrCreate(context.guildId!!, context.user.id)
            wallet.coins += 10
            wallet.coins
        }
        return "You have $coins coins."
    }
}
```

`updatedAt` moves forward when an entity's change is saved. A DSL `update` does not set it for you.

## Things to know

- Use tables and entities only inside `transaction`, and return plain values from it, not entities.
- Exposed runs a transaction again after an `SQLException`. Send messages after it, not inside it.
- `create` makes missing tables. It does not change existing ones.
- SQLite uses one connection, because it allows one writer at a time.
- Exposed and HikariCP log through SLF4J. Add `runtimeOnly("org.slf4j:slf4j-simple:2.0.17")` to see their logs.
- To use it next to `kiwi-data`, give both the same `database.url`.

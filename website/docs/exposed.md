# Exposed

`kiwi-exposed` connects [Exposed](https://github.com/JetBrains/Exposed) with a HikariCP pool. Both the DSL and the DAO work.
Add it with the driver of your database.

```kotlin
dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-exposed:0.1.0")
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

## DSL

```kotlin
object Notes : Table("notes") {
    val id = integer("id").autoIncrement()
    val userId = snowflake("user_id")
    val text = varchar("text", 200)

    override val primaryKey = PrimaryKey(id)
}

@Component
class NoteCommands(private val database: ExposedDatabase) {
    @OnStart
    suspend fun createTables() = database.create(Notes)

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
object Wallets : MemberTable("wallets") {
    val coins = integer("coins").default(0)
}

class Wallet(id: EntityID<Long>) : MemberEntity(id, Wallets) {
    var coins by Wallets.coins

    companion object : MemberEntityClass<Wallet>(Wallets)
}

@Component
class Coins(private val database: ExposedDatabase) {
    @OnStart
    suspend fun createTables() = database.create(Wallets)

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

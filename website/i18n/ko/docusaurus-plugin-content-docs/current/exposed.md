# Exposed 데이터베이스

SQLite, PostgreSQL, MySQL, MariaDB, H2에 데이터를 저장하고, 테이블은 Kotlin 객체로 씁니다.
[Exposed](https://github.com/JetBrains/Exposed)는 JetBrains의 DB 라이브러리이고, `kiwi-exposed`는 연결과 테이블 생성을
맡고 서버·멤버용 테이블을 미리 제공합니다. DSL과 DAO를 모두 쓸 수 있습니다.

모듈을 사용하는 DB의 드라이버와 함께 추가합니다.

```kotlin
dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-exposed:3.3.1")
    runtimeOnly("org.xerial:sqlite-jdbc:3.53.2.1")
}
```

| `DatabaseType` | 드라이버 |
|---|---|
| `SQLITE` | `org.xerial:sqlite-jdbc:3.53.2.1` |
| `POSTGRESQL` | `org.postgresql:postgresql:42.7.14` |
| `MYSQL` | `com.mysql:mysql-connector-j:9.7.0` |
| `MARIADB` | `org.mariadb.jdbc:mariadb-java-client:4.0.0` |
| `H2` | `com.h2database:h2:2.5.252` |

## 연결

`kiwi.properties`:

```properties
database.type=postgresql
database.host=localhost
database.name=mybot
database.user=mybot
# DATABASE_PASSWORD 환경 변수로 두는 것이 더 좋습니다
database.password=
# database.port=5432
# database.poolSize=10
```

SQLite는 `database.type=sqlite`만 있으면 됩니다. `database.name`을 적지 않으면 파일은 `data/kiwi.db`입니다.
JDBC 주소 전체를 `database.url`에 적어도 됩니다.

코드에서 연결할 수도 있습니다.

```kotlin
@Component
class Databases {
    @Bean
    fun database(): ExposedDatabase = ExposedDatabase.connect(
        DatabaseType.MARIADB, name = "mybot", user = "mybot", password = System.getenv("DB_PASSWORD"),
    ) {
        connectionTimeout = 10_000 // HikariCP 옵션은 모두 쓸 수 있습니다
    }
}
```

## 테이블 자동 생성

`object`에 `@Table`을 붙이면 봇이 시작할 때 없는 테이블을 만듭니다. 외래 키로 참조하는 테이블이 먼저
만들어집니다.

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

`@Table`을 import한 파일에서 `Table`은 어노테이션입니다. Exposed의 `Table` 클래스는 `ExposedTable`이라고
쓰세요. `org.jetbrains.exposed.v1.core.Table`을 함께 import하면 컴파일되지 않습니다.

- 애플리케이션 패키지(하위 포함) 안에 있어야 합니다. `@Profile`도 함께 쓸 수 있습니다.
- 없는 테이블만 만듭니다. 이미 있는 테이블에 컬럼을 추가하거나 바꾸지는 않습니다.
- `database.createTables=false`로 끌 수 있습니다.
- 데이터베이스 설정이 없으면 시작이 실패합니다.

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
    @Command("note", "메모 저장")
    suspend fun note(context: CommandContext, text: String): String {
        val count = database.transaction {
            Notes.insert {
                it[userId] = context.user.id
                it[Notes.text] = text
            }
            Notes.selectAll().where { Notes.userId eq context.user.id }.count()
        }
        return "저장했어요. 메모가 ${count}개 있어요."
    }
}
```

## DAO

봇에서 자주 저장하는 형태를 위한 테이블과 엔티티를 제공합니다.

| 테이블 | 엔티티 | 한 행의 단위 | 기본 컬럼 |
|---|---|---|---|
| `TimestampedTable` | `TimestampedEntity` | 무엇이든 | `id`, `createdAt`, `updatedAt` |
| `SnowflakeTable` | `SnowflakeEntity` | 서버, 사용자, 채널 | 디스코드 ID인 `id`, `createdAt`, `updatedAt` |
| `MemberTable` | `MemberEntity` | 서버의 멤버 | `guildId`, `userId`, `createdAt`, `updatedAt` |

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
    @Command("work", "코인 벌기")
    suspend fun work(context: CommandContext): String {
        val coins = database.transaction {
            val wallet = Wallet.getOrCreate(context.guildId!!, context.user.id)
            wallet.coins += 10
            wallet.coins
        }
        return "코인이 ${coins}개 있어요."
    }
}
```

엔티티의 변경이 저장되면 `updatedAt`이 갱신됩니다. DSL의 `update`는 자동으로 바꾸지 않습니다.

## 알아둘 점

- 테이블과 엔티티는 `transaction` 안에서만 쓰고, 밖으로는 엔티티가 아닌 값을 돌려주세요.
- Exposed는 `SQLException`이 나면 트랜잭션을 다시 실행합니다. 메시지는 트랜잭션이 끝난 뒤에 보내세요.
- `create`는 없는 테이블만 만듭니다. 기존 테이블은 바꾸지 않습니다.
- SQLite는 한 번에 하나만 쓸 수 있어서 커넥션을 하나만 씁니다.
- Exposed와 HikariCP는 SLF4J로 로그를 남깁니다. 보려면 `runtimeOnly("org.slf4j:slf4j-simple:2.0.17")`를 추가하세요.
- `kiwi-data`와 함께 쓸 때는 같은 `database.url`을 쓰세요.

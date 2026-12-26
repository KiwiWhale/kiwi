# 데이터베이스

`kiwi-data`는 JDBC를 코루틴에서 쓰기 편하게 감싼 작은 모듈입니다. 사용하는 DB의 드라이버와 함께 추가합니다.

```kotlin
dependencies {
    implementation("com.github.KiwiWhale.kiwi:kiwi-data:v0.1.0")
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

이후 어느 컴포넌트에서든 `Database`를 주입받습니다.

```kotlin
@Component
class Notes(private val database: Database) {
    @Ephemeral
    @Command("note", "메모 저장")
    suspend fun note(context: CommandContext, text: String): String {
        database.execute("INSERT INTO notes (user_id, text) VALUES (?, ?)", context.user.id, text)
        val count = database.queryOne("SELECT COUNT(*) AS n FROM notes WHERE user_id = ?", context.user.id) { it.int("n") }
        return "저장했어요. 메모가 ${count}개 있어요."
    }
}
```

값은 항상 `?` 자리에 인자로 넘기세요. 사용자가 입력한 글자를 SQL 문자열에 이어 붙이면 안 됩니다.

## 트랜잭션

`transaction`은 블록이 끝나면 커밋하고, 예외가 나면 롤백합니다.

```kotlin
@Component
class Bank(private val database: Database) {
    suspend fun pay(from: String, to: String, amount: Int) = database.transaction {
        val changed = execute("UPDATE wallet SET coins = coins - ? WHERE user_id = ? AND coins >= ?", amount, from, amount)
        check(changed == 1) { "코인이 부족합니다" }
        execute("UPDATE wallet SET coins = coins + ? WHERE user_id = ?", amount, to)
    }
}
```

## 마이그레이션

`src/main/resources/db/migration`의 파일이 봇이 시작할 때 버전 순서대로 한 번씩 실행됩니다.

```text
V1__create_notes.sql
V2__add_index.sql
```

실행한 버전은 `kiwi_migrations` 테이블에 기록됩니다. 트리거 본문은 지원하지 않습니다.

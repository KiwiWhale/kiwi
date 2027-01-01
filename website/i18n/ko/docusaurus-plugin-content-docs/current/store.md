# 데이터 저장

[데이터 저장](#store) · [서버별 설정](#settings) · [SQL 데이터베이스](#database)

## 데이터 저장 {#store}

`Store`는 봇을 껐다 켜도 남아야 하는 작은 값을 보관합니다. 포인트, 누가 고른 채널, 횟수 같은 것입니다. 키와 값뿐이라
설정할 것이 없습니다. 검색하고 조인해야 하는 데이터는 [데이터베이스](exposed)를 쓰세요.

```kotlin
@Component
class Points(private val store: Store) {
    @Command("work", "포인트 벌기")
    fun work(context: CommandContext) = "합계: ${store.increment("points.${context.user.id}", 10)}"
}
```

`Store`에는 `get`, `set`, `remove`, `getInt`, `getLong`, `getBoolean`, `increment`, `update`, `keys(prefix)`가 있습니다.
`data/store.properties`에 저장되며 `kiwi.store`로 바꿀 수 있습니다. 이 폴더는 git에 올리지 말고 백업하세요.

값이 바뀔 때마다 파일 전체를 다시 쓰고, 한 프로세스만 사용해야 합니다. 테스트에서는 메모리 저장소를 씁니다.

### 객체 저장하기

`save`와 `load`는 data class를 키 하나에 통째로 보관합니다.

```kotlin
data class Party(val channelId: String, val members: List<String> = emptyList())

store.save("party.$guildId", Party(channelId, listOf(userId)))
val party = store.load<Party>("party.$guildId")   // 저장한 적이 없으면 null
```

`io.github.kiwiwhale.kiwi.store`에서 import합니다. 속성은 글자, 숫자, 참/거짓, `Duration`, enum과 이들의 목록을 쓸 수
있습니다. 나중에 추가한 속성은 예전 데이터를 읽을 때 기본값이 됩니다. 서버마다 다른 설정이라면
[서버별 설정](store.md#settings)이 알아서 해 줍니다.

### 데이터베이스에 저장하기

[데이터베이스 모듈](store.md#database)이 있으면 한 줄로 저장소가 `kiwi_store` 테이블로 옮겨 갑니다.

```properties title="kiwi.properties"
database.url=jdbc:sqlite:data/kiwi.db
kiwi.store=database
```

코드는 그대로이고 패널, 예약 작업, 서버별 설정, 폼 기억도 함께 옮겨 갑니다. 처음 한 번은
`data/store.properties`에 있던 값을 복사합니다.

- 바뀐 값만 한 줄씩 쓰며, 데이터베이스를 함께 쓰는 프로세스끼리 값이 보입니다.
- `increment`와 `update`는 한 프로세스 안에서만 한 번에 처리됩니다.
- 호출이 데이터베이스를 기다리므로 봇과 가까운 곳에 두세요.

다른 저장 방식이 필요하면 `StoreBackend`와 `StoreProvider`를 구현해
`META-INF/services/io.github.kiwiwhale.kiwi.store.StoreProvider`에 적고, `kiwi.store`에 그 이름을 넣으세요.

## 서버별 설정 {#settings}

서버마다 다른 값입니다. 환영 문구, 로그 채널, 기능 켜고 끄기 같은 것입니다. 모든 속성에 기본값이 있는 data class로
만들면, 지금 서버의 값을 kiwi가 읽고 저장합니다.

```kotlin
data class WelcomeSettings(val message: String = "환영해요!", val channel: String? = null)

@Component
class Welcome {
    @Command("welcome", "환영 문구 보기")
    fun show(context: CommandContext) = context.settings<WelcomeSettings>().message

    @GuildOnly
    @RequirePermission(Permission.MANAGE_GUILD)
    @Command("set-welcome", "환영 문구 바꾸기")
    fun set(context: CommandContext, message: String): String {
        context.updateSettings<WelcomeSettings> { it.copy(message = message) }
        return "저장했어요."
    }
}
```

- `settings`는 저장한 값이 없거나 DM이면 기본값을 돌려줍니다.
- `updateSettings`는 읽기, 변경, 저장을 한 번에 합니다. 서버 안에서만 쓸 수 있습니다.
- 핸들러 밖에서는 `GuildSettings`를 주입받아 서버 ID로 `get`, `update`, `reset`을 호출합니다.
- 속성에는 `String`, `Int`, `Long`, `Double`, `Boolean`, `Duration`, enum과 이들의 `List`, `Set`을 쓸 수 있습니다.

설정은 [Store](store.md)에 저장됩니다. 데이터가 많거나 검색해야 하면 [데이터베이스](exposed.md)를 쓰세요.

### 폼으로 바꾸기

`editSettings`는 저장된 값이 채워진 모달을 열고, 보낸 내용을 저장합니다. 값마다 명령어를 만들 필요가 없습니다.

```kotlin
@GuildOnly
@RequirePermission(Permission.MANAGE_GUILD)
@Command("setup", "설정 바꾸기")
suspend fun setup(context: CommandContext) {
    context.editSettings<WelcomeSettings>("환영 인사") ?: return
    context.reply("저장했습니다.", ephemeral = true)
}
```

[폼](components.md#forms)의 규칙을 그대로 따릅니다. 프로퍼티는 25개까지이고, 첫 응답이어야 합니다. 비워 둔 칸은 기본값으로
돌아갑니다. 목록은 쉼표로 나누므로 값 안에는 쉼표를 넣을 수 없습니다.

## SQL 데이터베이스 {#database}

코루틴에서 SQL을 직접 실행합니다. `kiwi-data`는 JDBC를 얇게 감싼 모듈이며 트랜잭션과 마이그레이션을 지원합니다. 테이블을
Kotlin 객체로 다루고 싶다면 [Exposed](exposed)를 보세요.

### 준비

모듈과 사용하는 DB의 드라이버를 추가합니다.

```kotlin
dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-data:3.3.0")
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

### 트랜잭션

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

### 마이그레이션

`src/main/resources/db/migration`의 파일이 봇이 시작할 때 버전 순서대로 한 번씩 실행됩니다.

```text
V1__create_notes.sql
V2__add_index.sql
```

실행한 버전은 `kiwi_migrations` 테이블에 기록됩니다. 트리거 본문은 지원하지 않습니다.

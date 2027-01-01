# 데이터 저장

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

## 객체 저장하기

`save`와 `load`는 data class를 키 하나에 통째로 보관합니다.

```kotlin
data class Party(val channelId: String, val members: List<String> = emptyList())

store.save("party.$guildId", Party(channelId, listOf(userId)))
val party = store.load<Party>("party.$guildId")   // 저장한 적이 없으면 null
```

`io.github.kiwiwhale.kiwi.store`에서 import합니다. 속성은 글자, 숫자, 참/거짓, `Duration`, enum과 이들의 목록을 쓸 수
있습니다. 나중에 추가한 속성은 예전 데이터를 읽을 때 기본값이 됩니다. 서버마다 다른 설정이라면
[서버별 설정](settings)이 알아서 해 줍니다.

## 데이터베이스에 저장하기

[데이터베이스 모듈](database)이 있으면 한 줄로 저장소가 `kiwi_store` 테이블로 옮겨 갑니다.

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

# 데이터 저장

```kotlin
@Component
class Points(private val store: Store) {
    @Command("work", "포인트 벌기")
    fun work(context: CommandContext) = "합계: ${store.increment("points.${context.user.id}", 10)}"
}
```

`Store`에는 `get`, `set`, `remove`, `getInt`, `getLong`, `getBoolean`, `increment`, `update`, `keys(prefix)`가 있습니다.
`data/store.properties`에 저장되며 `kiwi.store`로 바꿀 수 있습니다. 이 폴더는 git에 올리지 말고 백업하세요.

값이 바뀔 때마다 파일 전체를 다시 쓰고, 한 프로세스만 사용해야 합니다. 데이터가 많거나 자주 바뀌면 데이터베이스
라이브러리를 추가해 컴포넌트로 감싸세요. 테스트에서는 메모리 저장소를 씁니다.

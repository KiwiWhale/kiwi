# 모듈

`kiwi-discord` 하나로 시작하고, 필요할 때 한 줄씩 더하면 됩니다.

| 모듈 | 하는 일 | 필요한 것 | 문서 |
|---|---|---|---|
| `kiwi-discord` | 명령어, 버튼, 이벤트, 디스코드 API. kiwi-core가 함께 옵니다. | Java 21 | [보기](commands.md) |
| `kiwi-data` | JDBC로 쓰는 SQL, 트랜잭션, 마이그레이션. | Java 21 | [보기](store.md#database) |
| `kiwi-exposed` | Exposed DSL·DAO와 HikariCP 풀. | Java 21 | [보기](exposed.md) |
| `kiwi-dashboard` | 서버 관리자가 설정을 바꾸는 웹 화면. | Java 21 | [보기](dashboard.md) |
| `kiwi-voice` | 봇이 직접 소리를 재생하고 녹음합니다. | Java 22, libdave | [보기](voice.md) |
| `kiwi-lavalink` | Lavalink 서버를 통한 음악. | Lavalink 4 | [보기](voice.md#music) |
| `kiwi-devtools` | 빌드하면 봇을 다시 시작합니다. | Java 21 | [보기](devtools.md) |
| `kiwi-test` | 디스코드 없이 함수를 실행해 테스트합니다. | Java 21 | [보기](testing.md) |

## 추가하기

필요한 줄만 남기세요.

```kotlin title="build.gradle.kts"
repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:3.3.0")
    implementation("io.github.kiwiwhale.kiwi:kiwi-data:3.3.0")
    implementation("io.github.kiwiwhale.kiwi:kiwi-exposed:3.3.0")
    implementation("io.github.kiwiwhale.kiwi:kiwi-dashboard:3.3.0")
    implementation("io.github.kiwiwhale.kiwi:kiwi-voice:3.3.0")
    implementation("io.github.kiwiwhale.kiwi:kiwi-lavalink:3.3.0")
    runtimeOnly("io.github.kiwiwhale.kiwi:kiwi-devtools:3.3.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:3.3.0")
}
```

## IntelliJ 플러그인

라이브러리가 아니라 IDE 플러그인입니다. [개발 도구](devtools.md#intellij)를 보세요.

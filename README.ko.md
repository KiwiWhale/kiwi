<p align="center">
  <img src="assets/banner.svg" alt="kiwi: Discord bots, made simple." width="100%">
</p>

<p align="center">
  <a href="README.md">English</a> · <b>한국어</b> · <a href="https://kiwiwhale.github.io/kiwi/ko/">문서</a>
</p>

# kiwi

디스코드 봇을 위한 코루틴 기반 Kotlin 프레임워크입니다. Spring 스타일 컴포넌트를 쓰고 한 줄로 시작하며,
게이트웨이와 REST 클라이언트를 직접 구현해 JDA나 Kord에 의존하지 않습니다.

```kotlin
@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

@Component
class Commands {
    @Command("ping", "봇이 살아 있는지 확인")
    fun ping() = "pong"

    @Command("dice", "주사위 굴리기")
    fun dice(@Option("면의 수") sides: Int = 6) = "주사위 결과: ${(1..sides).random()}"
}
```

## 기능

- **명령어:** 슬래시 명령, 하위 명령, 유저/메시지 메뉴, 자동완성, 어노테이션 또는 DSL
- **컴포넌트:** 버튼, 선택 메뉴, 모달, `kick:{target}` 같은 custom id 파라미터, `@InvokerOnly`
- **응답:** 자동 defer, 나만 보기 답장, 임베드, 파일 첨부, 마크다운 도우미
- **보호 장치:** 권한, 서버 전용, 사용자별 쿨다운, 인터셉터
- **이벤트:** `@Subscribe`, 필요한 인텐트 자동 추가
- **애플리케이션:** 생성자 주입, `@Primary`, 설정 바인딩, `@OnStart`, `@OnStop`, `@Every`
- **안전:** 기본적으로 아무도 멘션하지 않고, 내부 오류를 사용자에게 노출하지 않으며, 설정 실수는 시작할 때 알려줍니다
- **테스트:** 토큰과 네트워크 없이 봇을 실행

## 설치

JDK 21 이상이 필요합니다. 태그를 올리면 [JitPack](https://jitpack.io)으로 배포됩니다.

```kotlin
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation("com.github.KiwiWhale.kiwi:kiwi-discord:v0.1.0")
    testImplementation("com.github.KiwiWhale.kiwi:kiwi-test:v0.1.0")
}
```

## 예제 실행

1. [Discord Developer Portal](https://discord.com/developers/applications)에서 애플리케이션을 만들고 봇 토큰을 복사합니다.
2. `bot`, `applications.commands` 스코프로 서버에 초대합니다.
3. `kiwi.properties.example`을 `kiwi.properties`로 복사해 채우거나 `DISCORD_TOKEN` 환경 변수를 설정합니다.
4. `./gradlew :example:run`을 실행합니다.

개발 중에는 `discord.devGuild`를 설정하면 명령어 변경이 바로 반영됩니다.

> 명령어 등록은 애플리케이션의 명령어 목록을 코드에 선언된 것으로 **교체**합니다.

## 모듈

| 모듈 | 내용 |
|---|---|
| `kiwi-core` | 애플리케이션, 의존성 주입, 설정, 스케줄링 |
| `kiwi-discord` | 게이트웨이, REST, 명령어, 컴포넌트, 이벤트 |
| `kiwi-test` | `kiwiTest`와 가짜 디스코드 |
| `example` | 전체 예제 봇 |

## 아직 지원하지 않는 것

음성, Components V2 레이아웃, 대부분의 캐시와 관리 API. 도우미가 없는 API는
`DiscordClient.request`를 사용하세요.

## 라이선스

[Apache License 2.0](LICENSE)

---
slug: /
---

# 소개

kiwi는 Spring Boot의 프로그래밍 방식을 코루틴 기반 Kotlin 디스코드 봇으로 가져옵니다. 클래스를 선언하면
프레임워크가 객체를 만들고, 명령어를 등록하고, 알맞은 함수를 호출합니다.

```kotlin
@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()
```

시작 코드는 이게 전부입니다. 나머지는 패키지 스캔으로 찾는 컴포넌트입니다.

kiwi가 지키는 여섯 가지 원칙은 [철학](why.md#philosophy)에 있습니다.

빨리 만들고, 빨리 켜져요. 예제 봇은 명령어 35개를 등록하고 로그인하기까지 1.6~1.8초가 걸렸습니다(MacBook Pro,
Java 25, Gradle 빌드 시간 제외).

## Spring에서 넘어온다면

| Spring | kiwi |
|---|---|
| `@SpringBootApplication` | `@KiwiApplication` |
| `runApplication<App>()` | `kiwi<MyBot>()` |
| `@Component` `@Service` `@Repository` | `@Component` |
| `@Primary` | `@Primary` |
| `@ConfigurationProperties` | `@Config` |
| `@RequestMapping` | `@Command` |
| `@EventListener` | `@Subscribe` |
| `@Scheduled` | `@Every` |
| `@PostConstruct` `@PreDestroy` | `@OnStart` `@OnStop` |
| `application.properties` | `kiwi.properties` |

:::note

kiwi는 Spring에서 영감을 받았지만 Spring이 아니며, Spring의 모든 기능을 지원하지는 않습니다.

:::

## 설계

- **숨은 계층 없음.** 프록시나 바이트코드 생성 없이 `kotlin-reflect`로 연결합니다.
- **자체 디스코드 계층.** 게이트웨이와 REST를 JDK HTTP 클라이언트와 코루틴으로 구현했습니다.
- **필요할 때 모듈 추가.** `kiwi-data`는 데이터베이스, `kiwi-voice`는 음성을 담당합니다.

## 어디부터 읽을까

| 하고 싶은 것 | 읽을 곳 |
|---|---|
| 첫 봇 실행하기 | [시작하기](getting-started) |
| 보이는 코드 이해하기 | [kiwi가 동작하는 방식](concepts) |
| 명령어, 버튼, 폼 만들기 | [명령어](commands), [버튼](components), [폼](components.md#forms) |
| 무슨 일이 생길 때 반응하기 | [이벤트](events) |
| 데이터 남기기 | [데이터 저장](store), [Exposed](exposed) |
| 소리 틀기 | [음성](voice), [음악](voice.md#music) |
| 디스코드 없이 테스트하기 | [테스트](testing) |

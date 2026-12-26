---
sidebar_position: 1
slug: /
---

# 소개

kiwi는 코루틴 기반 Kotlin 디스코드 봇 프레임워크입니다. 함수를 작성하면 kiwi가 객체를 만들고, 명령어를 등록하고,
알맞은 함수를 호출합니다.

```kotlin
@Component
class Commands(private val scores: ScoreService) {
    @Command("score", "Show your score")
    fun score(context: CommandContext) = "You have ${scores.of(context.user.id)} points."
}
```

## 설계

- **Spring 스타일 컴포넌트.** `@Component` 클래스와 생성자 주입.
- **한 줄로 시작.** `kiwi<MyBot>()`가 디스코드와 스케줄링을 준비합니다. 직접 만든 플러그인은 `install`합니다.
- **숨은 계층 없음.** 프록시나 바이트코드 생성 없이 `kotlin-reflect`로 연결합니다.
- **자체 디스코드 계층.** 게이트웨이와 REST를 JDK HTTP 클라이언트와 코루틴으로 구현했습니다.

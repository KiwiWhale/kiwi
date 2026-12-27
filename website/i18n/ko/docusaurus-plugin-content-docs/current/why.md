# 왜 kiwi인가

직접 만들어야 했던 부분이 이미 들어 있습니다.

## 디스코드가 끊기 전에 원인을 알려 줍니다

특권 인텐트를 켜지 않으면 보통 종료 코드 4014만 보입니다. kiwi는 연결 전에 확인하고 어떤 스위치를 켜야 하는지 알려 줍니다.

```text
Switch these on before the bot can connect:
  - Server Members Intent (for GUILD_MEMBERS)
https://discord.com/developers/applications/<your id>/bot  ->  Privileged Gateway Intents
```

## 어노테이션 하나로 "정말 할까요?"

```kotlin
@Command("wipe", "전부 삭제")
@Confirm("정말 전부 삭제할까요?", yes = "삭제", no = "취소")
fun wipe() = "삭제했습니다."
```

명령어를 실행한 사람만 버튼을 누를 수 있고, 동의했을 때만 함수가 실행됩니다.

## 봇 전체를 단위 테스트로 돌립니다

```kotlin
@Test
fun ping() = kiwiTest<MyBot> {
    assertEquals("pong", slash("ping").content)
}
```

토큰도 네트워크도 필요 없습니다. 슬래시 명령어, 버튼, 모달, 이벤트를 가짜 디스코드에서 검사합니다.

## 그 밖에

- 전역 명령어가 바뀌지 않았으면 **재시작할 때 다시 등록하지 않습니다.**
- kiwi 자체 테스트가 **요청을 디스코드 OpenAPI 명세와 대조**합니다.
- **음악, 데이터베이스, 번역**이 같은 프로젝트의 모듈이며 의존성 주입으로 연결됩니다.
- **기본이 안전합니다.** 실수로 누군가를 멘션하지 않고, 예외 메시지가 사용자에게 노출되지 않습니다.

## kiwi, Kord, JDA 비교

2026년 12월 27일에 kiwi 2.1.0, [Kord](https://github.com/kordlib/kord) 0.18.1, [JDA](https://github.com/discord-jda/JDA) 6.8.0 기준으로 확인했습니다.

| | kiwi | Kord | JDA |
|---|---|---|---|
| 작성 언어 | Kotlin | Kotlin | Java |
| 라이선스 | Apache-2.0 | MIT | Apache-2.0 |
| 실행 환경 | JVM 21+ | JVM, JS | Java 8+ |
| 코루틴 | 내장 | 내장 | jda-ktx 추가 |
| 명령어 프레임워크 | 내장: 어노테이션 또는 DSL | Kord Extensions 추가 | 빌더와 리스너 |
| 의존성 주입·설정 | 내장 | — | — |
| 가짜 디스코드 테스트 도구 | 내장 | — | — |
| 음성 | `kiwi-voice`, Java 22+ | 실험 단계 | DAVE 라이브러리 추가 |
| 음악 대기열 | 내장 또는 `kiwi-lavalink` | — | 외부 라이브러리 |
| 가려진(난독화) 채널 | 지원 | 스냅샷 빌드 | 6.7.0부터 지원 |
| 메시지 검색 | 지원 | — | 6.5.0부터 지원 |
| 검증된 기간 | 신생 | 안정적 | 가장 길고 넓음 |

"—"는 해당 프로젝트가 자체 기능으로 안내하지 않는다는 뜻입니다. 별도 라이브러리가 있을 수 있습니다.

**다른 것을 고르는 편이 나은 경우:** Java 8~20이 필요하거나, 오랜 실사용 검증과 많은 질문·답변 자료가 중요하면 JDA, JavaScript에서 도는 Kotlin이나 원본 API에 가까운 접근이 필요하면 Kord입니다. kiwi는 신생 프로젝트라 커뮤니티가 작고, 대형 봇에서 검증되지 않았으며, 샤드는 한 프로세스에서만 돌립니다.

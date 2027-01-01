# kiwi 소개

[왜 kiwi인가](#why) · [철학](#philosophy) · [kiwi가 하지 않는 것](#limitations)

## 왜 kiwi인가 {#why}

직접 만들어야 했던 부분이 이미 들어 있습니다.

### 디스코드가 끊기 전에 원인을 알려 줍니다

특권 인텐트를 켜지 않으면 보통 종료 코드 4014만 보입니다. kiwi는 연결 전에 확인하고 어떤 스위치를 켜야 하는지 알려 줍니다.

```text
Switch these on before the bot can connect:
  - Server Members Intent (for GUILD_MEMBERS)
https://discord.com/developers/applications/<your id>/bot  ->  Privileged Gateway Intents
```

### 어노테이션 하나로 "정말 할까요?"

```kotlin
@Command("wipe", "전부 삭제")
@Confirm("정말 전부 삭제할까요?", yes = "삭제", no = "취소")
fun wipe() = "삭제했습니다."
```

명령어를 실행한 사람만 버튼을 누를 수 있고, 동의했을 때만 함수가 실행됩니다.

### 봇 전체를 단위 테스트로 돌립니다

```kotlin
@Test
fun ping() = kiwiTest<MyBot> {
    assertEquals("pong", slash("ping").content)
}
```

토큰도 네트워크도 필요 없습니다. 슬래시 명령어, 버튼, 모달, 이벤트를 가짜 디스코드에서 검사합니다.

### 그 밖에

- 명령어가 바뀌지 않았으면 **재시작할 때 다시 등록하지 않습니다.**
- kiwi 자체 테스트가 **요청을 디스코드 OpenAPI 명세와 대조**합니다.
- **음악, 데이터베이스, 번역**이 같은 프로젝트의 모듈이며 의존성 주입으로 연결됩니다.
- **기본이 안전합니다.** 실수로 누군가를 멘션하지 않고, 예외 메시지가 사용자에게 노출되지 않습니다.

### kiwi, Kord, JDA 비교

2026년 12월 27일에 kiwi 3.0.0, [Kord](https://github.com/kordlib/kord) 0.18.1, [JDA](https://github.com/discord-jda/JDA) 6.8.0 기준으로 확인했습니다.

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

**다른 것을 고르는 편이 나은 경우:** Java 8~20이 필요하거나, 오랜 실사용 검증과 많은 질문·답변 자료가 중요하면 JDA, JavaScript에서 도는 Kotlin이나 원본 API에 가까운 접근이 필요하면 Kord입니다. kiwi는 신생 프로젝트라 커뮤니티가 작고, 대형 봇에서 검증되지 않았습니다.

## 철학 {#philosophy}

**타입과 함수만 쓰면, 연결은 kiwi가 합니다.** kiwi에 무엇을 넣고 어떤 모양으로 만들지는 이 여섯 가지로 정합니다.

### 1. 함수가 곧 기능

함수에 어노테이션을 붙이면 명령어, 버튼, 패널, 예약 작업이 됩니다. 따로 등록하지 않습니다.

```kotlin
@Command("ping", "Check that the bot is alive")
fun ping() = "pong"
```

### 2. 타입이 곧 화면

매개변수는 옵션이 되고 data class는 모달이 됩니다. Discord JSON이 아니라 데이터를 적습니다.

```kotlin
data class Report(val title: String, val detail: String?)

val report = context.form<Report>("Report") ?: return
```

### 3. 이름은 명사 하나

`@Command`, `@Panel`, `@Task`, `@Variable`. 무엇인지 말할 수 있으면 이름도 짐작할 수 있습니다.

### 4. 껐다 켜도 이어진다

예약 작업, 패널, 서버 설정, 기억한 폼 입력은 따로 저장하지 않아도 남습니다.

```kotlin
@Remember
data class Profile(val nickname: String, val bio: String?)
```

### 5. 일찍, 말로 실패한다

잘못 적은 선언이나 꺼진 인텐트는 알아챌 수 있는 가장 이른 때에 무엇을 고칠지 알려 줍니다.

### 6. 따로 말하지 않으면 안전하게

실수로 멘션하지 않고, 예외 내용은 로그에만 남고, 사용자가 입력한 글에는 변수를 채우지 않습니다.

### kiwi가 넣지 않는 것

- **따라갈 수 없는 마법.** 프록시나 바이트코드 생성 없이 `kotlin-reflect`만 씁니다.
- **쓰지 않는 무게.** 코어는 작게 두고, 데이터베이스·음성·음악은 따로 모듈로 둡니다.
- **같은 일을 하는 두 번째 방법.** 첫 번째 방법으로 안 될 때만 추가합니다.

`@ExceptionHandler`, `@ChannelTypes`처럼 명사 하나가 아닌 예전 이름도 있습니다. 기존 코드가 계속 컴파일되도록 그대로 두고, 이 원칙은 새 이름에 적용합니다.

## kiwi가 하지 않는 것 {#limitations}

- 음성은 Java 22 이상과 libdave 라이브러리가 필요합니다. 영상과 화면 공유는 없습니다.
- 음성은 Opus를 재생합니다. 다른 형식은 ffmpeg가 필요하고, `play`에는 볼륨·효과 조절이 없습니다.
- 헬퍼가 없는 API는 `DiscordClient.request`로 호출합니다.
- 쿨다운, 락, 캐시는 프로세스끼리 공유하지 않습니다. [샤드 나누기](scaling)를 참고하세요.
- 아주 큰 봇에서는 아직 운영해 본 적이 없습니다.
- kiwi는 Kotlin 라이브러리입니다. Java용 API는 없습니다.
- 대시보드는 TLS 없이 `127.0.0.1`에서 열립니다. 밖에 공개하려면 HTTPS 리버스 프록시 뒤에 두세요.
- 음성 메시지는 Ogg Opus 파일로 보냅니다. 다른 형식을 바꿔 주지는 않습니다.

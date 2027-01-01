<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/ko/"><img src="assets/banner.png" alt="kiwi: Discord bots, made simple." width="100%"></a>
</p>

<p align="center">
  <a href="https://central.sonatype.com/artifact/io.github.kiwiwhale.kiwi/kiwi-core"><img src="https://img.shields.io/maven-central/v/io.github.kiwiwhale.kiwi/kiwi-core?style=flat-square&labelColor=12343B&label=Maven%20Central&color=9BD33F" alt="Maven Central"></a>
  <a href="https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework"><img src="https://img.shields.io/jetbrains/plugin/v/37965?style=flat-square&labelColor=12343B&label=IntelliJ%20plugin&color=9BD33F" alt="IntelliJ plugin"></a>
  <a href="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/KiwiWhale/kiwi/ci.yml?branch=main&style=flat-square&labelColor=12343B&label=build" alt="build"></a>
</p>

<p align="center">자체 게이트웨이와 REST 클라이언트 위에 만든, 코루틴 기반 Kotlin 디스코드 봇 프레임워크.<br><b>타입과 함수만 쓰면, 나머지는 kiwi가 연결합니다.</b></p>

<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/ko/"><b>문서</b></a> &nbsp;&nbsp;
  <a href="#빠른-시작"><b>빠른 시작</b></a> &nbsp;&nbsp;
  <a href="https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework"><b>IDE 플러그인</b></a> &nbsp;&nbsp;
  <a href="#비교"><b>비교</b></a> &nbsp;&nbsp;
  <a href="README.md"><b>English</b></a>
</p>

<p align="center"><sub>Kotlin 2.5 · Java 21+ · Discord API v10 · Apache-2.0</sub></p>

<p align="center">
  <img src="assets/demo.gif" alt="@Command 함수가 Discord 답장을 고쳐 가는 모습을 그린 일러스트" width="100%">
</p>

- **기다리는 것이 평범한 코드입니다.** 확인받고, 되묻고, `Flow`를 답장으로 흘리고, `@Timeout`으로 취소합니다.
- **함수 하나가 기능 하나.** 어노테이션을 붙이면 명령어, 버튼, 패널, 예약 작업이 됩니다. 등록할 것이 없습니다.
- **타입이 곧 화면.** 매개변수는 옵션이 되고 data class는 모달이 됩니다.
- **껐다 켜도 이어짐.** 예약 작업, 패널, 설정, 기억한 입력이 저장됩니다.
- **디스코드 없이 테스트.** 가짜 디스코드와 테스트 라이브러리가 함께 있습니다.

## 기능

| 영역 | 들어 있는 것 |
|---|---|
| **명령어** | 슬래시, 유저·메시지 메뉴, 텍스트 명령어, DSL, 자동 완성, `/help` |
| **상호작용** | 버튼, 메뉴, 모달, 투표, `confirm` `paginate` `choose` `awaitModal` |
| **폼** | data class가 곧 모달, `@Placeholder` `@Default` `@Options` `@Remember`, 직접 만드는 `@Variable` |
| **보호 장치** | `@RequirePermission` `@RequireRole` `@OwnerOnly` `@Cooldown` `@SameVoice` `@Timeout` `@Lock`, `@Guard`로 직접 만들기 |
| **디스코드** | 이벤트 63종, 포럼, 스레드, 제재, 웹훅, 자동 관리, 메시지 검색 |
| **애플리케이션** | `@Component` `@Config` `@Profile` `@Every` `@Cron`, 번역, `Store` |
| **데이터** | 마이그레이션이 있는 `kiwi-data`, 또는 HikariCP와 Exposed |
| **음성** | 재생, 대기열, 녹음, Lavalink, 재시작 뒤 이어 재생, 여러 채널용 워커 봇 |
| **실행** | 한 개 또는 여러 프로세스 샤딩, `/health`·`/metrics`, 파일·DB 저장소, 실행 가능한 jar 하나 |
| **개발** | 자체 테스트 라이브러리, 고치면 다시 시작(`kiwi-devtools`), [IntelliJ 플러그인](https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework) |

## 빠른 시작

**1.** kiwi를 추가합니다 (Java 21 이상).

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "2.5.0"
    application
}

repositories { mavenCentral() }

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:3.3.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:3.3.0")
}

// kiwi 자체 테스트 실행기: ./gradlew test, 골라서는 ./gradlew test -Pfilter=ping
val kiwiTest = tasks.register<JavaExec>("kiwiTest") {
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("io.github.kiwiwhale.kiwi.check.Runner")
    args(sourceSets.test.get().output.classesDirs.asPath)
    providers.gradleProperty("filter").orNull?.let { args("--filter", it) }
}
tasks.test {
    dependsOn(kiwiTest)
    enabled = false // kotlin.test를 쓰려면 지우기
}

application { mainClass.set("mybot.MyBotKt") }
```

**2.** 명령어를 작성합니다.

```kotlin
// src/main/kotlin/mybot/MyBot.kt
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.kiwi

@KiwiApplication
class MyBot

fun main() {
    kiwi<MyBot>()
}

@Component
class Commands {
    @Command("ping", "봇이 살아 있는지 확인")
    fun ping() = "pong"
}
```

**3.** `.env`에 토큰을 넣고 `./gradlew run`을 실행합니다.

```bash
DISCORD_TOKEN=YOUR_TOKEN
DISCORD_DEV_GUILD=YOUR_SERVER_ID
```

로그에 나온 초대 링크를 열고 `/ping`을 입력하세요. 준비된 프로젝트로 시작하려면 [`template`](template) 폴더를 복사하면 됩니다.

> [!NOTE]
> `.env`는 git에 올리지 마세요. 명령어를 등록하면 봇의 기존 명령어 목록이 코드의 명령어로 **교체**됩니다.

## 둘러보기

### 클래스가 곧 모달

```kotlin
enum class Reason { SPAM, ABUSE, OTHER }

@Remember
data class Report(
    @Placeholder("한 줄로 적어 주세요") val title: String,
    @Default("{name}") val writer: String,
    @Options("rooms") val room: String,
    val reason: Reason = Reason.OTHER,
)

@Component
class Reports {
    @Options("rooms")
    fun rooms() = listOf("lobby", "games")

    @Command("report", "신고하기")
    suspend fun report(context: CommandContext) {
        val report = context.form<Report>("신고") ?: return
        context.reply("${report.title} (${report.room})", ephemeral = true)
    }
}
```

### 값을 담는 버튼

```kotlin
data class Vote(val topic: String, val agree: Boolean)

@Component
class Votes {
    @Command("vote", "찬반 묻기")
    fun vote(topic: String) = message {
        content = topic
        row {
            button(Vote(topic.take(50), agree = true), "찬성", ButtonStyle.SUCCESS)
            button(Vote(topic.take(50), agree = false), "반대", ButtonStyle.DANGER)
        }
    }

    @Button
    suspend fun voted(context: ComponentContext, vote: Vote) =
        context.reply("${vote.topic}: ${vote.agree}", ephemeral = true)
}
```

### 스스로 갱신되는 메시지

```kotlin
@Component
class Board(private val bot: DiscordBot) {
    @Panel("status", every = "1m")
    fun status() = embed {
        title = "상태"
        field("서버", "${bot.guildCount}", inline = true)
    }
}

@Component
class BoardCommands(private val panels: Panels) {
    @Ephemeral
    @Command("board", "여기에 상태 패널 두기")
    suspend fun board(context: CommandContext): String {
        panels.show("status", context.channelId!!)
        return "두었습니다"
    }
}
```

### 재시작해도 남는 예약

```kotlin
@Component
class Reminders(private val client: DiscordClient, private val tasks: Tasks) {
    @Command("remind", "나중에 알려 주기")
    fun remind(context: CommandContext, hours: Int, text: String): String {
        tasks.after(hours.hours, ::deliver, context.user.id, text)
        return "$hours시간 뒤에 알려 드릴게요."
    }

    @Task
    suspend fun deliver(userId: String, text: String) {
        client.directMessage(userId, text)
    }
}
```

### 테스트

```kotlin
class PingTest {
    @Test
    fun `answers ping`() = kiwiTest<MyBot> {
        assertEquals("pong", slash("ping").content)
    }
}

// 블록으로도 쓸 수 있습니다
val pingTests = botTests<MyBot>("ping") {
    test("answers pong") { slash("ping") shouldReply "pong" }
}
```

### 나만의 변수

```kotlin
@Component
class Wallet(private val store: Store) {
    @Variable("coins")
    fun coins(user: User) = store.getInt("coins.${user.id}")

    @Command("wallet", "내 코인 보기")
    suspend fun wallet(context: CommandContext) = context.fill("{name}님의 코인: {coins}")
}
```

### Components V2 레이아웃

<p align="center">
  <img src="assets/components.svg" alt="컨테이너 안에 텍스트, 구분선, 섹션, 갤러리, 선택 메뉴, 버튼이 배치된 그림" width="100%">
</p>

`container` `section` `text` `gallery` `separator` `fileCard` `collapsible` `overflow`. 이것을 쓰는 메시지에는 `content`와 임베드를 함께 넣을 수 없습니다.

### 코루틴

```kotlin
@Command("build", "빌드 실행")
@Timeout("1m")
@Lock
fun build(): Flow<String> = flow {
    emit("컴파일 중…")      // 답장
    compile()
    emit("테스트 중…")      // 그 답장을 수정
    test()
    emit("완료 ✅")
}
```

컴포넌트는 봇이 꺼질 때 취소되는 `CoroutineScope`도 받을 수 있습니다.

### 작지만 자주 쓰는 것

```kotlin
// resources/emojis/play.png 는 이미 봇의 이모지입니다
button("play", "재생", emoji = emojis.of("play"))

live.show("player:$guildId", channelId, panel)          // 메시지 하나를 계속 수정
client.send(channelId, notice).deleteAfter(6.seconds)
store.save("party.$guildId", party)                     // data class를 키 하나에
quietly("정리") { client.delete(channelId, id) }
```

### 음악

```kotlin
@Command("radio", "링크나 검색어로 재생")
suspend fun radio(context: CommandContext, query: String): String {
    val player = lavalink.join(context) ?: return "먼저 음성 채널에 들어가 주세요."
    val track = lavalink.load("ytsearch:$query").first ?: return "찾지 못했습니다."
    player.play(track)
    return "넣었습니다: ${track.title}"
}
```

`kiwi-lavalink`는 [Lavalink](https://lavalink.dev) 서버를 사용합니다. `kiwi-voice`는 봇이 직접 재생합니다 (Java 22+, ffmpeg, libdave). 한 서버에서는 둘 중 하나만 쓰세요.

## kiwi로 만든 봇

[**kiwi-music**](https://github.com/KiwiWhale/kiwi-music): 플레이어 패널, 대기열, 가사를 갖춘 직접 호스팅용 음악 봇입니다. kiwi 봇 전체를 읽어 보기에 좋습니다.

## IDE 플러그인

JetBrains Marketplace의 [**Kiwi Bot Framework**](https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework)입니다. IntelliJ IDEA 2025.1 이상에서 씁니다.
IDE의 **Settings → Plugins → Marketplace**에서 `Kiwi Bot Framework`를 검색해 설치합니다.

| | |
|---|---|
| **테스트 실행** | 테스트마다 ▶, 그것만 실행하거나 디버그 |
| **연결 보기** | 명령어·버튼·이벤트·컴포넌트가 쓰이는 곳으로 이동, Kiwi 도구 창 |
| **실수 찾기** | 거절되는 명령어 이름, 답 없는 버튼, 빠진 번역, 잘못된 일정을 빠른 수정과 함께 |
| **덜 쓰기** | 설정·번역 키 자동완성, 파일·라이브 템플릿, 메뉴에서 새 봇 |

[안내](https://kiwiwhale.github.io/kiwi/ko/docs/devtools#intellij) · [소스](kiwi-intellij)

## 비교

2026년 12월 27일 확인: kiwi 3.0.0, [Kord](https://github.com/kordlib/kord) 0.18.1, [JDA](https://github.com/discord-jda/JDA) 6.8.0

| | kiwi | Kord | JDA |
|---|:-:|:-:|:-:|
| 언어 | Kotlin | Kotlin | Java |
| 라이선스 | Apache-2.0 | MIT | Apache-2.0 |
| 실행 환경 | JVM 21+ | JVM, JS | Java 8+ |
| 코루틴 | 내장 | 내장 | jda-ktx 추가 |
| 명령어 | 어노테이션 또는 DSL | Kord Extensions 추가 | 빌더와 리스너 |
| 의존성 주입·설정 | 내장 | — | — |
| 가짜 디스코드 테스트 도구 | 내장 | — | — |
| 음성 | Java 22+ | 실험 단계 | DAVE 라이브러리 추가 |
| 음악 대기열 | 내장 또는 Lavalink | — | 외부 라이브러리 |
| 난독화 채널 | 지원 | 스냅샷 빌드 | 6.7.0부터 |
| 메시지 검색 | 지원 | — | 6.5.0부터 |
| 검증된 기간 | 신생 | 안정적 | 가장 길고 넓음 |

<sub>"—": 해당 프로젝트가 자체 기능으로 안내하지 않는다는 뜻입니다. 별도 라이브러리가 있을 수 있습니다.</sub>

**다른 것이 나은 경우:** Java 8~20이 필요하거나 오랜 실사용 검증이 중요하면 JDA, JavaScript에서 도는 Kotlin이 필요하면 Kord입니다. kiwi는 신생 프로젝트라 커뮤니티가 작고, 대형 봇에서 검증되지 않았습니다.

## 모듈

| 모듈 | 역할 |
|---|---|
| [`kiwi-core`](kiwi-core) | 애플리케이션, 의존성 주입, 설정, 스케줄, 저장소 |
| [`kiwi-discord`](kiwi-discord) | 게이트웨이, REST, 명령어, 컴포넌트, 이벤트 |
| [`kiwi-data`](kiwi-data) | 데이터베이스와 마이그레이션 |
| [`kiwi-exposed`](kiwi-exposed) | HikariCP와 Exposed DSL·DAO |
| [`kiwi-voice`](kiwi-voice) | 음성 재생과 녹음, Java 22 이상 |
| [`kiwi-lavalink`](kiwi-lavalink) | Lavalink 서버를 통한 음악 |
| [`kiwi-dashboard`](kiwi-dashboard) | 웹에서 서버별 설정 |
| [`kiwi-test`](kiwi-test) | 가짜 디스코드로 테스트 |
| [`kiwi-check`](kiwi-check) | kiwi 자체 테스트 라이브러리: `@Test`, 테스트 블록, 실행기 |
| [`kiwi-devtools`](kiwi-devtools) | 개발 중 빌드하면 봇을 다시 시작 |

[`example`](example) 봇에서 전부 확인할 수 있습니다: `./gradlew :example:run`

## 문서

[시작하기](https://kiwiwhale.github.io/kiwi/ko/docs/getting-started) · [철학](https://kiwiwhale.github.io/kiwi/ko/docs/why#philosophy) · [명령어](https://kiwiwhale.github.io/kiwi/ko/docs/commands) · [폼](https://kiwiwhale.github.io/kiwi/ko/docs/components#forms) · [변수](https://kiwiwhale.github.io/kiwi/ko/docs/messages#variables) · [패널](https://kiwiwhale.github.io/kiwi/ko/docs/panels) · [테스트](https://kiwiwhale.github.io/kiwi/ko/docs/testing) · [예제](https://kiwiwhale.github.io/kiwi/ko/#examples) · [API](https://kiwiwhale.github.io/kiwi/api/)

## 기여

이슈와 PR을 환영합니다. [CONTRIBUTING.ko.md](CONTRIBUTING.ko.md)를 참고하세요. 배포 방법은 [PUBLISHING.md](PUBLISHING.md)에 있습니다. 영상·화면 공유는 아직 지원하지 않습니다. 질문과 아이디어는 [Discussions](https://github.com/KiwiWhale/kiwi/discussions)에 남겨 주세요.

## Star History

<a href="https://www.star-history.com/?repos=kiwiwhale%2Fkiwi&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=kiwiwhale/kiwi&type=date&theme=dark&legend=top-left" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=kiwiwhale/kiwi&type=date&legend=top-left" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=kiwiwhale/kiwi&type=date&legend=top-left" />
 </picture>
</a>

<p align="center">
  <a href="LICENSE">Apache License 2.0</a><br>
  <sub>Discord, Spring과 관련이 없는 프로젝트입니다.</sub>
</p>

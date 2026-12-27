<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/ko/"><img src="assets/banner.png" alt="kiwi: Discord bots, made simple." width="100%"></a>
</p>

<p align="center">
  <a href="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml"><img src="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml/badge.svg" alt="build"></a>
  <a href="https://central.sonatype.com/artifact/io.github.kiwiwhale.kiwi/kiwi-core"><img src="https://img.shields.io/maven-central/v/io.github.kiwiwhale.kiwi/kiwi-core?style=flat-square&label=Maven%20Central&labelColor=12343B&color=9BD33F" alt="Maven Central"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.5-9BD33F?style=flat-square&labelColor=12343B&logo=kotlin&logoColor=F4FBE4" alt="Kotlin 2.5">
  <img src="https://img.shields.io/badge/Java-21%2B-9BD33F?style=flat-square&labelColor=12343B&logo=openjdk&logoColor=F4FBE4" alt="Java 21+">
  <img src="https://img.shields.io/badge/Discord_API-v10-9BD33F?style=flat-square&labelColor=12343B&logo=discord&logoColor=F4FBE4" alt="Discord API v10">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache--2.0-9BD33F?style=flat-square&labelColor=12343B" alt="License Apache-2.0"></a>
</p>

<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/ko/"><b>문서</b></a> &nbsp;·&nbsp;
  <a href="#빠른-시작">빠른 시작</a> &nbsp;·&nbsp;
  <a href="#왜-kiwi인가">왜 kiwi인가</a> &nbsp;·&nbsp;
  <a href="#비교">비교</a> &nbsp;·&nbsp;
  <a href="CHANGELOG.md">변경 기록</a> &nbsp;·&nbsp;
  <a href="README.md">English</a>
</p>

<br>

<p align="center">코루틴 네이티브 Kotlin 디스코드 봇 프레임워크.<br><b>함수를 쓰면, kiwi가 명령어로 만듭니다.</b></p>

<p align="center">
  <img src="assets/flow.svg" alt="@Command를 붙인 Kotlin 함수가 디스코드의 /work 명령어에 답하는 그림" width="100%">
</p>

## 빠른 시작

**1.** kiwi를 추가합니다.

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "2.5.0"
    application
}

repositories { mavenCentral() }

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:2.0.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:2.0.0")
    testImplementation(kotlin("test"))
}

application { mainClass.set("mybot.MyBotKt") }
```

**2.** 명령어를 만듭니다.

```kotlin
// src/main/kotlin/mybot/MyBot.kt
package mybot

@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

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

로그에 나온 초대 링크를 열고 `/ping`을 입력하세요. [`template`](template) 폴더를 복사해서 시작해도 됩니다.

> [!NOTE]
> `.env`는 git에 올리지 마세요. 명령어 등록은 봇의 명령어 목록을 코드에 있는 것으로 **교체**합니다.

## 왜 kiwi인가

<table>
<tr>
<td width="50%"><b>함수가 곧 명령어</b><br>매개변수는 옵션이 되고, 반환값은 답장이 됩니다.</td>
<td width="50%"><b>연결할 것이 없음</b><br>의존성 주입, 설정, 명령어 등록이 들어 있습니다.</td>
</tr>
<tr>
<td><b>바로 고칠 수 있는 오류</b><br>꺼져 있는 특권 인텐트를 연결 전에 알려 줍니다.</td>
<td><b>토큰 없이 테스트</b><br>봇 전체가 가짜 디스코드에서 돌아갑니다.</td>
</tr>
<tr>
<td><b>객체에서 바로</b><br><code>message.reply()</code>, <code>channel.send()</code>, <code>member.kick()</code></td>
<td><b>기본이 안전함</b><br>실수로 멘션하지 않고, 예외 메시지가 사용자에게 노출되지 않습니다.</td>
</tr>
</table>

### 버튼

```kotlin
@Component
class Vote(private val store: Store) {
    @Command("vote", "투표 시작")
    fun vote(topic: String) = message {
        content = topic
        row {
            button("vote:yes", "찬성", ButtonStyle.SUCCESS)
            button("vote:no", "반대", ButtonStyle.DANGER)
        }
    }

    @Button("vote:{answer}")
    fun count(answer: String) = "$answer: ${store.increment("vote.$answer")}"
}
```

### 폼: 클래스가 곧 모달

```kotlin
enum class Reason { SPAM, ABUSE, OTHER }

data class Report(
    val title: String,
    @Field("What happened", long = true) val detail: String?,
    val reason: Reason = Reason.OTHER,
    val proof: Attachment?,          // 유저, 역할, 채널, 파일도 됩니다
)

@Command("report", "Report something")
suspend fun report(context: CommandContext) {
    val report = context.form<Report>("Report") ?: return
    context.reply("Got ${report.title} (${report.reason})", ephemeral = true)
}
```

### 패널: 스스로 갱신되는 메시지

```kotlin
@Component
class Board(private val bot: DiscordBot) {
    @Panel("status", every = "1m")
    fun status() = embed {
        title = "Status"
        field("Servers", "${bot.guildCount}", inline = true)
    }
}

@Component
class BoardCommands(private val panels: Panels) {
    @Ephemeral
    @Command("board", "Put the status panel here")
    suspend fun board(context: CommandContext): String {
        panels.show("status", context.channelId!!)
        return "Done"
    }
}
```

### 예약: 재시작해도 유지

```kotlin
@Component
class Reminders(private val client: DiscordClient, private val tasks: Tasks) {
    @Command("remind", "Remind me later")
    fun remind(context: CommandContext, hours: Int, text: String): String {
        tasks.after(hours.hours, ::deliver, context.user.id, text)
        return "I'll remind you in $hours hour(s)."
    }

    @Task
    suspend fun deliver(userId: String, text: String) {
        client.directMessage(userId, text)
    }
}
```

### 물어보기

```kotlin
@Command("wipe", "전부 삭제")
@Confirm("정말 전부 삭제할까요?")
fun wipe() = "삭제했습니다."

@Command("feedback", "의견 보내기")
suspend fun feedback(context: CommandContext) {
    val form = context.awaitModal("의견 보내기") { short("title", "제목") } ?: return
    form.reply("받았습니다: ${form.field("title")}")
}
```

### 포럼

```kotlin
@Post("workshop")
suspend fun opened(post: ThreadChannel) {
    if (post.forum()!!.openPosts(post.ownerId).size > 2) {
        post.send("글은 두 개까지 열 수 있어요.")
        post.close()
    }
}
```

### 테스트

```kotlin
@Test
fun ping() = kiwiTest<MyBot> {
    assertEquals("pong", slash("ping").content)
}
```

<details>
<summary><b>Components V2 레이아웃</b></summary>
<br>

<p align="center">
  <img src="assets/components.svg" alt="컨테이너 안에 텍스트, 구분선, 섹션, 갤러리, 선택 메뉴, 버튼이 배치된 그림" width="100%">
</p>

`container` `section` `text` `gallery` `separator` `fileCard`. 이것을 쓰는 메시지에는 `content`와 임베드를 함께 넣을 수 없습니다.

</details>

<details>
<summary><b>음악</b></summary>
<br>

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

</details>

## 기능

| 영역 | 들어 있는 것 |
|---|---|
| **명령어** | 슬래시, 유저·메시지 메뉴, 텍스트 명령어, DSL, 자동 완성, `/help` |
| **상호작용** | 버튼, 메뉴, 모달, 투표, `confirm` `paginate` `choose` `awaitModal` |
| **보호 장치** | `@RequirePermission` `@RequireRole` `@OwnerOnly` `@Cooldown`, `@Guard`로 직접 만들기 |
| **디스코드** | 이벤트 63종, 포럼, 스레드, 제재, 웹훅, 자동 관리, 메시지 검색 |
| **애플리케이션** | `@Component` `@Config` `@Profile` `@Every` `@Cron`, 번역, `Store` |
| **데이터** | 마이그레이션이 있는 `kiwi-data`, 또는 HikariCP와 Exposed |
| **음성** | 재생, 대기열, 녹음, Lavalink, 여러 채널용 워커 봇 |
| **실행** | 자동 샤딩, 캐시 정책, 실행 가능한 jar 하나 (`shadowJar`) |

## 비교

2026년 12월 27일 확인: kiwi 2.0.0, [Kord](https://github.com/kordlib/kord) 0.18.1, [JDA](https://github.com/discord-jda/JDA) 6.8.0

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

**다른 것이 나은 경우:** Java 8~20이 필요하거나 오랜 실사용 검증이 중요하면 JDA, JavaScript에서 도는 Kotlin이 필요하면 Kord입니다. kiwi는 신생 프로젝트라 커뮤니티가 작고, 대형 봇에서 검증되지 않았으며, 샤드는 한 프로세스에서만 돌립니다.

## 모듈

| 모듈 | 역할 |
|---|---|
| [`kiwi-core`](kiwi-core) | 애플리케이션, 의존성 주입, 설정, 스케줄, 저장소 |
| [`kiwi-discord`](kiwi-discord) | 게이트웨이, REST, 명령어, 컴포넌트, 이벤트 |
| [`kiwi-data`](kiwi-data) | 데이터베이스와 마이그레이션 |
| [`kiwi-exposed`](kiwi-exposed) | HikariCP와 Exposed DSL·DAO |
| [`kiwi-voice`](kiwi-voice) | 음성 재생과 녹음, Java 22 이상 |
| [`kiwi-lavalink`](kiwi-lavalink) | Lavalink 서버를 통한 음악 |
| [`kiwi-test`](kiwi-test) | 가짜 디스코드로 테스트 |

[`example`](example) 봇에서 전부 확인할 수 있습니다: `./gradlew :example:run`

## 문서

<table>
<tr><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/getting-started"><b>시작하기</b></a><br><sub>설치와 실행</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/commands"><b>명령어</b></a><br><sub>옵션, 하위 명령</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/components"><b>컴포넌트</b></a><br><sub>버튼, 모달, 레이아웃</sub></td></tr>
<tr><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/objects"><b>객체 다루기</b></a><br><sub>답장, 전송, 권한</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/forum"><b>포럼</b></a><br><sub>글과 태그</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/interactive"><b>묻고 기다리기</b></a><br><sub>확인창, 페이지</sub></td></tr>
<tr><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/events"><b>이벤트</b></a><br><sub>@Subscribe</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/actions"><b>서버 관리</b></a><br><sub>채널, 역할</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/cache"><b>캐시</b></a><br><sub>멤버, 권한 계산</sub></td></tr>
<tr><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/database"><b>데이터베이스</b></a><br><sub>조회, 마이그레이션</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/voice"><b>음성</b></a><br><sub>재생과 녹음</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/ko/docs/testing"><b>테스트</b></a><br><sub>토큰 없이</sub></td></tr>
</table>

## 기여

이슈와 PR을 환영합니다. [CONTRIBUTING.ko.md](CONTRIBUTING.ko.md)를 참고하세요. 배포 방법은 [PUBLISHING.md](PUBLISHING.md)에 있습니다. 영상·화면 공유와 여러 프로세스 샤딩은 아직 지원하지 않습니다.

<p align="center">
  <a href="LICENSE">Apache License 2.0</a><br>
  <sub>Discord, Spring과 관련이 없는 프로젝트입니다.</sub>
</p>

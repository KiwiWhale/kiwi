<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/ko/"><img src="assets/banner.png" alt="kiwi: Discord bots, made simple." width="100%"></a>
</p>

<p align="center">
  <a href="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml"><img src="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml/badge.svg" alt="build"></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.5-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.5">
  <img src="https://img.shields.io/badge/Java-21%2B-f89820?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21+">
  <img src="https://img.shields.io/badge/Discord_API-v10-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Discord API v10">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache--2.0-6db33f?style=for-the-badge" alt="License Apache-2.0"></a>
  <a href="https://central.sonatype.com/artifact/io.github.kiwiwhale.kiwi/kiwi-core"><img src="https://img.shields.io/maven-central/v/io.github.kiwiwhale.kiwi/kiwi-core?style=for-the-badge&label=Maven%20Central" alt="Maven Central"></a>
</p>

<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/ko/">문서</a> ·
  <a href="#빠른-시작">빠른 시작</a> ·
  <a href="#컴포넌트">컴포넌트</a> ·
  <a href="#더-많은-예제">더 많은 예제</a> ·
  <a href="CHANGELOG.md">변경 기록</a>
</p>

<p align="center"><a href="README.md">English</a> · <b>한국어</b></p>

---

**kiwi**는 디스코드 봇을 위한 Spring 스타일 Kotlin 프레임워크입니다. 클래스를 쓰고 어노테이션을 붙이면 프레임워크가 만들고, 연결하고, 등록합니다.

<table>
<tr>
<td width="33%" valign="top">
<h3 align="center">어노테이션</h3>
<p align="center">명령어, 버튼, 이벤트는 어노테이션을 붙인 평범한 함수입니다.</p>
</td>
<td width="33%" valign="top">
<h3 align="center">한 줄로 시작</h3>
<p align="center"><code>kiwi&lt;MyBot&gt;()</code> 하나로 스캔, 주입, 등록, 연결까지 합니다.</p>
</td>
<td width="33%" valign="top">
<h3 align="center">모든 컴포넌트</h3>
<p align="center">버튼, 선택 메뉴, 모달, Components V2 레이아웃.</p>
</td>
</tr>
<tr>
<td width="33%" valign="top">
<h3 align="center">자체 클라이언트</h3>
<p align="center">게이트웨이와 REST를 직접 구현했습니다. JDA, Kord를 쓰지 않습니다.</p>
</td>
<td width="33%" valign="top">
<h3 align="center">기본이 안전</h3>
<p align="center">실수로 멘션이 가지 않고, 내부 오류가 사용자에게 보이지 않습니다.</p>
</td>
<td width="33%" valign="top">
<h3 align="center">쉬운 테스트</h3>
<p align="center">토큰과 네트워크 없이 봇 전체를 테스트합니다.</p>
</td>
</tr>
</table>

## 기능

| 기능 | 어노테이션과 API |
|---|---|
| 의존성 주입 | `@Component` `@Bean` `@Config` `@Profile` `@Primary` |
| 라이프사이클과 스케줄 | `@OnStart` `@OnStop` `@Every` `@Cron` `@EventListener` |
| 명령어 | `@Command` `@UserCommand` `@MessageCommand` 또는 DSL, `/help` |
| 옵션 | `@Option` `@Range` `@Length` `@Choices` `@Autocomplete` |
| 컴포넌트 | `@Button` `@Select` `@Modal`, 버튼 줄과 메뉴, 이모지, 투표, 모달의 선택·파일 입력 |
| 레이아웃 (Components V2) | `container` `section` `text` `gallery` `separator` `fileCard` |
| 대화 | `confirm` `paginate` `awaitComponent` `awaitEvent` |
| 보호 장치 | `@RequirePermission` `@RequireBotPermission` `@RequireRole` `@GuildOnly` `@OwnerOnly` `@InvokerOnly` `@Cooldown`, `@Guard`로 직접 만들기 |
| 텍스트 명령어 | `@TextCommand`, 접두사 변경 가능 |
| DM | `context.dm()` `context.askDm()` |
| 서버별 설정 | `context.settings<T>()` `context.updateSettings<T>()` |
| 캐시와 권한 | `bot.cache` `loadMembers` `permissions` `canModerate` |
| 다국어와 확장 | `@Localized` `@UserInstall` `@ChannelTypes`, 자동 샤딩 |
| 이벤트 | `@Subscribe`, 이벤트 63종, 인텐트 자동 추가 |
| 서버 관리 | `DiscordClient`: 메시지, 채널, 스레드, 역할, 제재, 웹훅, 이모지, 스티커, 사운드보드, 일정, 자동 관리, 초대 |
| 에러 처리 | `@ExceptionHandler` `onError` |
| 번역 | `context.t()`, `lang/ko.properties` |
| 데이터 저장 | `Store` |
| 데이터베이스 | `Database`, 트랜잭션, 마이그레이션 (`kiwi-data`) |
| Exposed | HikariCP와 DSL·DAO, `@Table` 자동 생성: SQLite, PostgreSQL, MySQL, MariaDB, H2 (`kiwi-exposed`) |
| 음성 | 참가, 재생, 대기열, 녹음, 종단 간 암호화 (`kiwi-voice`) |
| 워커 봇 | jar 하나로 봇 계정 여러 개, 음성 채널마다 하나 (`discord.workers`) |
| 테스트 | `kiwiTest` `FakeDiscord` |

봇을 시작하려면 [`template`](template) 폴더를 복사하세요.

## 빠른 시작

`build.gradle.kts`

```kotlin
plugins {
    kotlin("jvm") version "2.5.0"
    application
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:1.0.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:1.0.0")
    testImplementation(kotlin("test"))
}

application {
    mainClass.set("mybot.MyBotKt")
}
```

> 위 좌표는 1.0.0이 Maven Central에 배포된 뒤부터 동작합니다. 그 전에는 이 저장소에서 `./gradlew publishToMavenLocal`을 실행하고, `mavenLocal()`을 추가한 뒤 `io.github.kiwiwhale.kiwi:kiwi-discord:1.0.0`을 사용하세요.

`src/main/kotlin/mybot/MyBot.kt`

```kotlin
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

`kiwi.properties`

```properties
discord.token=YOUR_TOKEN
discord.devGuild=YOUR_SERVER_ID
```

`./gradlew run`으로 실행하고, 로그에 나온 초대 링크를 연 다음 `/ping`을 입력합니다. `Cannot register commands`로 멈추면 봇이 아직 그 서버에 없는 것이니, 초대한 뒤 다시 실행하세요. `kiwi.properties`는 git에 올리지 말고, 원하면 `DISCORD_TOKEN` 환경 변수를 쓰세요.

> 명령어 등록은 애플리케이션의 명령어 목록을 코드에 있는 것으로 **교체**합니다.

<details>
<summary><b>예제 봇의 시작 로그</b></summary>
<br>

```text
  ██   ██   ██████   ██      ██   ██████
  ██  ██      ██     ██      ██     ██
  █████       ██     ██  ██  ██     ██
  ██  ██      ██     ██ ████ ██     ██
  ██   ██   ██████    ███  ███    ██████

  Discord bots, made simple.   v1.0.0 · Java 25

INFO  kiwi.discord - Invite the bot: https://discord.com/oauth2/authorize?client_id=...
INFO  kiwi.discord - Registered 28 command(s) globally
INFO  example - Logged in as kiwi
INFO  kiwi - ExampleBot started in 475 ms (12 components)
```

</details>

## 컴포넌트

컨테이너, 섹션, 갤러리로 메시지를 꾸미고, 클릭은 `@Button`과 `@Select`로 받습니다.

<p align="center">
  <img src="assets/components.svg" alt="컨테이너 안에 텍스트, 구분선, 섹션, 갤러리, 선택 메뉴, 버튼이 배치된 그림" width="100%">
</p>

<p align="center"><sub>레이아웃 구성을 보여 주는 그림입니다. 실제 모양은 디스코드 스타일로 그려집니다.</sub></p>

```kotlin
private const val IMAGES = "https://example.com"

@Component
class Status {
    @Command("status", "서버 상태")
    fun status() = message {
        container(accent = Colors.KIWI) {
            text("## 서버 상태\n모두 정상입니다.")
            separator()
            section("**시즌 3 시작**\n금요일 전에 참가하면 얼리버드 배지를 드립니다.", thumbnail = "$IMAGES/kiwi.png")
            separator()
            gallery("$IMAGES/1.png", "$IMAGES/2.png", "$IMAGES/3.png")
            stringSelect("region", placeholder = "지역을 고르세요") {
                option("asia", "아시아")
                option("europe", "유럽")
            }
            row {
                button("join", "참가", ButtonStyle.SUCCESS)
                button("rules", "규칙", ButtonStyle.SECONDARY)
                button("leave", "나가기", ButtonStyle.DANGER)
            }
        }
    }

    @Button("join")
    fun join() = "환영합니다!"
}
```

`container`, `section`, `text`, `gallery`, `separator`, `fileCard`를 쓰는 메시지에는 `content`와 임베드를 함께 넣을 수 없습니다. `text()`를 사용하세요.

### 값이 있는 버튼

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
    fun count(answer: String) = message {
        content = "$answer: ${store.increment("vote.$answer")}"
        ephemeral = true
    }
}
```

### 선택 메뉴와 모달

```kotlin
@Component
class Tickets {
    @Command("ticket", "문의하기")
    fun ticket() = message {
        stringSelect("kind", placeholder = "어떤 내용인가요?") {
            option("bug", "버그")
            option("idea", "아이디어")
        }
    }

    @Select("kind")
    suspend fun kind(context: ComponentContext, values: List<String>) =
        context.showModal("ticket:${values.first()}", "새 문의") {
            short("title", "제목")
            paragraph("body", "내용", required = false)
        }

    @Ephemeral
    @Modal("ticket:{kind}")
    fun submit(kind: String, title: String, body: String?) = "$kind 문의를 등록했습니다: $title"
}
```

## 더 많은 예제

눌러서 펼쳐 보세요.

<details>
<summary><b>옵션 규칙, 하위 명령, 유저 메뉴</b></summary>
<br>

```kotlin
@Component
class Tools {
    @Command("roll", "주사위 굴리기")
    fun roll(@Range(min = 1, max = 10) count: Int = 1) = List(count) { (1..6).random() }.joinToString()

    @Command("tag add", "태그 추가")
    fun addTag(
        @Length(min = 2, max = 30) name: String,
        @Choices("public", "private") scope: String = "public",
    ) = "$name ($scope)"

    @UserCommand("손 흔들기")
    fun wave(user: User) = "👋 ${user.mention}"
}
```

</details>

<details>
<summary><b>확인창과 페이지</b></summary>
<br>

이 버튼들은 명령을 실행한 사람만 누를 수 있습니다.

```kotlin
@Component
class Dialogs {
    @Command("reset", "데이터 초기화")
    suspend fun reset(context: CommandContext) {
        if (!context.confirm("정말 초기화할까요?")) return
        context.reply("초기화했습니다.")
    }

    @Command("rules", "서버 규칙")
    suspend fun rules(context: CommandContext) = context.paginate(
        listOf(embed { title = "1. 서로 존중하기" }, embed { title = "2. 도배 금지" }),
    )
}
```

</details>

<details>
<summary><b>이벤트</b></summary>
<br>

`MemberJoin`은 Developer Portal에서 Server Members 인텐트를 켜야 합니다.

```kotlin
@Component
class Welcome(private val client: DiscordClient) {
    @Subscribe
    suspend fun joined(event: MemberJoin) {
        client.send("CHANNEL_ID", "${event.member.displayName}님, 환영합니다!")
    }
}
```

</details>

<details>
<summary><b>제재</b></summary>
<br>

```kotlin
@Component
class Moderation(private val client: DiscordClient) {
    @GuildOnly
    @Ephemeral
    @RequirePermission(Permission.MODERATE_MEMBERS)
    @RequireBotPermission(Permission.MODERATE_MEMBERS)
    @Command("mute", "타임아웃")
    suspend fun mute(context: CommandContext, member: Member, @Range(min = 1, max = 1440) minutes: Int): String {
        client.timeout(context.guildId!!, member.user.id, minutes.minutes)
        return "${member.displayName}님을 ${minutes}분 동안 타임아웃했습니다."
    }
}
```

</details>

<details>
<summary><b>데이터 저장과 주기 작업</b></summary>
<br>

`Store`는 `data/`에 저장되는 작은 파일입니다. 데이터가 많으면 데이터베이스를 쓰세요.

```kotlin
@Component
class Coins(private val store: Store, private val bot: DiscordBot) {
    @Command("work", "코인 벌기")
    fun work(context: CommandContext) = "${store.increment("coins.${context.user.id}", 10)} 코인"

    @Every("10m")
    suspend fun status() = bot.presence("${bot.guildCount} 개 서버", ActivityType.WATCHING)
}
```

</details>

<details>
<summary><b>캐시와 권한</b></summary>
<br>

```kotlin
@Component
class Info(private val bot: DiscordBot) {
    @GuildOnly
    @Command("whois", "멤버 정보")
    fun whois(context: CommandContext, member: Member): String {
        val guildId = context.guildId!!
        val roles = member.roleIds.mapNotNull { bot.cache.role(guildId, it)?.name }
        val manages = bot.cache.permissions(guildId, member.user.id)?.contains(Permission.MANAGE_GUILD) == true
        return "${member.displayName}: ${roles.joinToString()}" + if (manages) " (관리자)" else ""
    }
}
```

</details>

<details>
<summary><b>웹훅</b></summary>
<br>

웹훅 URL은 비밀 값이므로 설정(`NEWS_WEBHOOK`)에서 읽으세요.

```kotlin
@Config("news")
data class NewsConfig(val webhook: String)

@Component
class News(private val client: DiscordClient, private val config: NewsConfig) {
    @OnStart
    suspend fun announce() {
        client.send(Webhook.fromUrl(config.webhook), "봇이 켜졌습니다.", username = "kiwi news")
    }
}
```

</details>

<details>
<summary><b>테스트</b></summary>
<br>

토큰과 네트워크가 필요 없습니다.

```kotlin
class BotTest {
    @Test
    fun ping() = kiwiTest<MyBot> {
        assertEquals("pong", slash("ping").content)
    }
}
```

</details>

## 모듈

| 모듈 | 역할 |
|---|---|
| [`kiwi-core`](kiwi-core) | 애플리케이션, 의존성 주입, 설정, 스케줄, 저장소 |
| [`kiwi-discord`](kiwi-discord) | 게이트웨이, REST, 명령어, 컴포넌트, 이벤트 |
| [`kiwi-data`](kiwi-data) | 데이터베이스와 마이그레이션 |
| [`kiwi-exposed`](kiwi-exposed) | HikariCP와 Exposed DSL·DAO |
| [`kiwi-voice`](kiwi-voice) | 음성 재생과 녹음, Java 22 이상 |
| [`kiwi-test`](kiwi-test) | 가짜 디스코드로 테스트 |
| [`example`](example) | 전체 예제 봇 |

예제는 `./gradlew :example:run`으로 실행합니다. `./gradlew build`를 하면 jar가 `target/`에 생깁니다.

## 문서

| 페이지 | 내용 |
|---|---|
| [시작하기](https://kiwiwhale.github.io/kiwi/ko/docs/getting-started) | 설치하고 첫 봇 실행 |
| [명령어](https://kiwiwhale.github.io/kiwi/ko/docs/commands) | 슬래시 명령, 옵션, 하위 명령 |
| [컴포넌트](https://kiwiwhale.github.io/kiwi/ko/docs/components) | 버튼, 메뉴, 모달, 레이아웃 |
| [묻고 기다리기](https://kiwiwhale.github.io/kiwi/ko/docs/interactive) | 확인창, 페이지, 대기 |
| [서버 관리](https://kiwiwhale.github.io/kiwi/ko/docs/actions) | 제재, 채널, 웹훅 |
| [캐시와 권한](https://kiwiwhale.github.io/kiwi/ko/docs/cache) | 서버, 채널, 멤버, 권한 계산 |
| [음성](https://kiwiwhale.github.io/kiwi/ko/docs/voice) | 재생, 녹음, libdave 설치 |
| [워커 봇](https://kiwiwhale.github.io/kiwi/ko/docs/workers) | jar 하나로 여러 음성 채널 동시 사용 |
| [데이터베이스](https://kiwiwhale.github.io/kiwi/ko/docs/database) | 조회, 트랜잭션, 마이그레이션 |
| [테스트](https://kiwiwhale.github.io/kiwi/ko/docs/testing) | 디스코드 없이 테스트 |

## 아직 지원하지 않는 것

영상·화면 공유, 여러 프로세스에 걸친 샤딩은 지원하지 않습니다. 도우미가 없는 API는 `DiscordClient.request`를 사용하세요.

## 기여

[CONTRIBUTING.ko.md](CONTRIBUTING.ko.md)를 참고하세요. 배포 방법은 [PUBLISHING.md](PUBLISHING.md)에 있습니다.

## 라이선스

[Apache License 2.0](LICENSE)

---

<p align="center"><sub>Discord, Spring과 관련이 없는 프로젝트입니다.</sub></p>

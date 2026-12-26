# 시작하기

JDK 21 이상이 필요합니다.

## 1. 의존성 추가

```kotlin title="build.gradle.kts"
repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:0.1.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:0.1.0")
}
```

이 좌표는 0.1.0이 Maven Central에 배포된 뒤부터 사용할 수 있습니다.

## 2. 봇 작성

```kotlin title="src/main/kotlin/com/example/bot/MyBot.kt"
package com.example.bot

@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

@Component
class Commands {
    @Command("ping", "Check that the bot is alive")
    fun ping() = "pong"
}
```

`kiwi`는 애플리케이션 클래스의 패키지를 스캔하므로, 컴포넌트는 그 패키지나 하위 패키지에 두세요.

## 3. 설정하고 실행

```properties title="kiwi.properties"
discord.token=YOUR_TOKEN
discord.devGuild=YOUR_SERVER_ID
```

이 파일은 버전 관리에서 제외하거나, 대신 `DISCORD_TOKEN` 환경 변수를 사용하세요. `bot`, `applications.commands`
스코프로 봇을 초대하고 실행한 뒤 `/ping`을 입력합니다.

## 시작 템플릿

저장소의 `template` 폴더를 복사해 바로 시작할 수 있습니다. 명령어, 서버별 설정, 번역, 테스트가 들어 있습니다.

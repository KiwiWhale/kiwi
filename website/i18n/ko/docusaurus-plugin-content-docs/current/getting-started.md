# 시작하기

JDK 21 이상이 필요합니다.

## 1. 의존성 추가

```kotlin title="build.gradle.kts"
repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:3.3.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:3.3.0")
}

// kiwi 테스트 실행기: ./gradlew test  또는 ./gradlew test -Pfilter=ping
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
```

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

```bash title=".env"
DISCORD_TOKEN=YOUR_TOKEN
DISCORD_DEV_GUILD=YOUR_SERVER_ID
```

이 파일은 git에 올리지 마세요. `bot`, `applications.commands`
스코프로 봇을 초대하고 실행한 뒤 `/ping`을 입력합니다.

IntelliJ IDEA를 쓴다면 [kiwi 플러그인](devtools.md#intellij)으로 테스트를 바로 실행하고, 쓰면서 실수를 찾을 수 있습니다.

## 시작 템플릿

저장소의 `template` 폴더를 복사해 바로 시작할 수 있습니다. 명령어, 서버별 설정, 번역, 테스트가 들어 있습니다.

## Docker

[템플릿](https://github.com/KiwiWhale/kiwi/tree/main/template)에 `Dockerfile`이 있습니다.

```bash
docker build -t my-bot .
docker run -d --env-file .env -v my-bot-data:/app/data my-bot
```

토큰은 컨테이너를 켤 때 `.env`에서 읽고 이미지에는 들어가지 않습니다. `kiwi.properties`도 이미지에서 빠지니, 그 설정은
`.env`로 옮기거나 파일을 `/app/kiwi.properties`로 연결하세요.

## 고치면 다시 시작

```kotlin title="build.gradle.kts"
runtimeOnly("io.github.kiwiwhale.kiwi:kiwi-devtools:3.3.0")
```

넣으면 컴파일된 클래스가 바뀔 때마다 봇이 다시 시작합니다. IDE에서 빌드(⌘F9 또는 Ctrl+F9)하거나, `./gradlew run` 옆에
`./gradlew -t classes`를 켜 두세요. 고친 코드 때문에 시작하지 못하면 알려 주고 다음 수정을 기다립니다. jar로 실행하거나
`kiwi.devtools=false`면 동작하지 않습니다.

---
id: dashboard
title: 웹 대시보드
---

서버 관리자가 브라우저에서 서버 설정을 바꿀 수 있게 합니다.

```kotlin title="build.gradle.kts"
implementation("io.github.kiwiwhale.kiwi:kiwi-dashboard:3.3.1")
```

```kotlin
@Dashboard("Welcome")
data class Welcome(
    @Field("Message", long = true) val message: String = "Hello!",
    @Range(1, 10) val limit: Int = 3,
    val enabled: Boolean = true,
)

@Component
class DashboardCommands(private val dashboard: WebDashboard) {
    @Command("dashboard", "Edit this server's settings")
    suspend fun open(context: CommandContext) = dashboard.open(context)
}
```

```properties title="kiwi.properties"
kiwi.dashboard.port=8080
```

값은 평소처럼 `context.settings<Welcome>()`로 읽습니다. 문자열, 숫자, `Boolean`, `Duration`, enum, 그리고 이들의 목록을 쓸 수 있고 모두 기본값이 필요합니다.

## 접근 권한

비밀번호는 없습니다. `open`은 서버 관리 권한을 확인한 뒤, 10분 안에 한 번만 쓸 수 있는 링크를 본인에게만 보냅니다. 열린 화면은 30분간 유지되고 그 서버만 보여줍니다. 봇을 다시 시작하면 모두 끊깁니다.

## 외부에 열기

기본으로는 `127.0.0.1`에서만 받습니다. 다른 사람이 접속하게 하려면 HTTPS를 붙인 리버스 프록시를 앞에 두고 `kiwi.dashboard.url=https://bot.example.com`을 설정하세요. 받는 주소는 `kiwi.dashboard.host`로 바꿉니다.

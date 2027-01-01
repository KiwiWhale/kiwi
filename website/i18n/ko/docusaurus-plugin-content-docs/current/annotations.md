# 어노테이션 전체 목록

찾아볼 때 쓰는 전체 표입니다. 어노테이션은 모듈의 `annotation` 패키지에 있습니다. 예:
`io.github.kiwiwhale.kiwi.discord.annotation`.

## 애플리케이션

| 어노테이션 | 대상 | 역할 |
|---|---|---|
| `@KiwiApplication` | 클래스 | 애플리케이션 클래스. 이 패키지를 스캔합니다 |
| `@Component` | 클래스 | kiwi가 생성자 주입으로 만듭니다 |
| `@Table` | object | `kiwi-exposed`가 시작할 때 테이블 생성 |
| `@Primary` | 클래스, 함수 | 같은 타입의 컴포넌트가 여럿일 때 선택됩니다 |
| `@Bean` | 함수 | 반환값을 주입할 수 있게 함 |
| `@Profile("dev")` | 클래스, 함수 | 해당 프로필에서만 로드, `"!dev"`는 나머지 |
| `@Config("prefix")` | 클래스 | `prefix.*` 설정을 생성자에 연결합니다 |
| `@OnStart` `@OnStop` | 함수 | 애플리케이션이 시작하거나 멈출 때 실행합니다 |
| `@Every("5m")` | 함수 | 반복 실행합니다 |
| `@Cron("0 9 * * *")` | 함수 | 달력 일정에 맞춰 실행 |
| `@Task` | function | 나중에 한 번 실행, 재시작해도 유지 |
| `@EventListener` | 함수 | 매개변수 타입의 발행된 객체를 받음 |

## 핸들러

| 어노테이션 | 함수가 호출되는 때 |
|---|---|
| `@Command("name")` | 슬래시 명령어. 공백을 넣으면 하위 명령어가 됩니다 |
| `@TextCommand("name")` | `!name` 같은 채팅 메시지 |
| `@UserCommand` `@MessageCommand` | 컨텍스트 메뉴 명령어 |
| `@Autocomplete(command, option)` | 옵션을 입력할 때 |
| `@Button("id")` `@Select("id")` | 컴포넌트 사용. ID의 `{name}` 부분은 매개변수가 됩니다. ID가 없으면 data class를 받습니다 |
| `@Modal("id")` | 모달 제출 |
| `@Panel("name")` | kiwi가 계속 갱신하는 메시지 |
| `@Subscribe` | 게이트웨이 이벤트. 매개변수 타입으로 고릅니다 |
| `@ExceptionHandler` | 예외를 던진 명령어, 컴포넌트, 모달 |
| `@Variable("name")` | 글의 `{name}`을 채울 때 |
| `@Options("name")` | 그 이름의 메뉴가 있는 폼이 열릴 때 |

## 옵션

| 어노테이션 | 역할 |
|---|---|
| `@Option(description, name)` | 옵션의 설명이나 이름을 지정합니다 |
| `@Range(min, max)` | 숫자 범위 |
| `@Length(min, max)` | 문자열 길이 |
| `@Choices("a", "b")` | 고를 수 있는 값 |
| `@ChannelTypes(...)` | 보여 줄 채널 종류 |
| `@Localized(locale, ...)` | 다른 언어의 이름과 설명 |

## 핸들러 규칙

| 어노테이션 | 역할 |
|---|---|
| `@RequirePermission(...)` | 사용자에게 이 권한이 필요합니다 |
| `@RequireBotPermission(...)` | 봇에게 이 권한이 필요합니다 |
| `@RequireRole("Mod")` | 사용자에게 이 역할 중 하나가 있어야 함 |
| `@Guard(Check::class)` | 직접 만든 어노테이션에 붙여 검사 규칙으로 만듦 |
| `@SameVoice` | 음성 채널에 있어야 합니다. 봇이 있으면 같은 채널 |
| `@Timeout("10s")` | 더 오래 걸리면 핸들러를 취소합니다 |
| `@Lock` | 사용자마다 한 번에 하나만 |
| `@GuildOnly` | DM에서는 쓸 수 없습니다 |
| `@OwnerOnly` | `discord.owners`의 사용자만 |
| `@Cooldown(seconds)` | 사용자별 쿨다운 |
| `@InvokerOnly` | 메시지를 만든 사람만 컴포넌트를 쓸 수 있습니다 |
| `@Ephemeral` | 호출한 사람에게만 답이 보입니다 |
| `@UserInstall` | 사용자가 자기 계정에 명령어를 추가할 수 있습니다 |

## 폼

| 어노테이션 | 역할 |
|---|---|
| `@Field(label, placeholder, description, long)` | 칸의 모양 |
| `@Placeholder("...")` | 빈 칸의 회색 글 |
| `@Default("...")` | 미리 적혀 있는 값 |
| `@Options("name")` | 실행 중에 정하는 선택지 |
| `@Remember` | 지난번 입력을 다시 채움 |

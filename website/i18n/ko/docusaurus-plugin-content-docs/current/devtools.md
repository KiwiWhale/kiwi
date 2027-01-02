# 개발 도구

[고치면 다시 시작](#devtools) · [IntelliJ 플러그인](#intellij)

## 고치면 다시 시작 {#devtools}

끄고 다시 켜는 일을 없애 줍니다. `kiwi-devtools`를 넣으면 코드를 빌드할 때마다 봇이 알아서 다시 시작합니다.

```kotlin title="build.gradle.kts"
runtimeOnly("io.github.kiwiwhale.kiwi:kiwi-devtools:3.3.1")
```

봇을 켠 뒤 빌드하세요. IDE에서 ⌘F9 또는 Ctrl+F9를 누르거나, 다른 터미널에 `./gradlew -t classes`를 켜 두면 됩니다.
봇이 멈추고 같은 프로세스에서 새 클래스로 시작합니다.

- 고친 코드 때문에 시작하지 못하면 알려 주고 다음 수정을 기다립니다.
- jar로 실행하면 동작하지 않습니다.
- `kiwi.devtools=false`로 끕니다.

작업 중 이벤트, 요청, 상호작용을 보려면 `kiwi.debug=true`를 설정하세요.

## IntelliJ 플러그인 {#intellij}

IntelliJ IDEA가 kiwi를 이해하게 해 줍니다. 여백에서 테스트를 실행하고, 버튼에서 처리하는 코드로 이동하고, 입력하는 동안
실수를 알려 줍니다. 선택 사항이며 IntelliJ IDEA 2025.1 이상이 필요합니다.

### 설치

IDE의 **Settings → Plugins → Marketplace**에서 `Kiwi Bot Framework`를 검색해 설치하고 재시작합니다.
웹에서는 [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework)에서 볼 수 있습니다.

#### 직접 빌드

```bash
git clone https://github.com/KiwiWhale/kiwi.git
cd kiwi/kiwi-intellij
./gradlew buildPlugin
```

**Settings → Plugins → ⚙ → Install Plugin from Disk…** 에서 `kiwi/target/kiwi-intellij-*.zip`을 고르고 재시작합니다.

### 테스트 실행

`@Test` 함수, 테스트 클래스, `tests { }`·`botTests { }` 블록과 그 안의 `test` 옆에 ▶가 붙은 키위새가 나타납니다.
그것만 `./gradlew test -Pfilter=…`로 실행하거나 디버그하므로, 프로젝트에 [시작하기](getting-started)의
`kiwiTest` 태스크가 있어야 합니다.

### 이동

- 컴포넌트 옆의 키위 단면을 누르면 주입되는 생성자로, 매개변수에서는 그것을 만드는 곳으로 갑니다.
- 처리 함수 옆에서는 명령어와 자동 완성, 버튼·모달과 그것을 보내는 코드, 이벤트 처리 함수와 발행하는 곳을 잇습니다.
- **Kiwi** 도구 창에 명령어, 버튼, 이벤트, 일정, 컴포넌트가 모입니다. 검색하고 더블클릭해 열며, 위의 버튼으로
  봇 실행·디버그와 jar 빌드를 합니다.
- kiwi만 호출하는 함수는 "사용 안 함"으로 흐려지지 않습니다.

**Run Bot**은 열린 프로젝트 폴더에서 `./gradlew run`을 실행합니다. `application` 플러그인을 쓰는 모듈이 그 모듈의
토큰으로 켜집니다. 함께 열리는 콘솔에서 멈춥니다.

### 검사와 빠른 수정

| 찾는 것 | 빠른 수정 (⌥⏎ 또는 Alt+Enter) |
|---|---|
| Discord가 거절하는 명령어 이름·설명 | 이름을 소문자로 |
| 두 번 선언한 명령어나 id | |
| 처리 함수가 없는 버튼 | `@Button` 함수 만들기 |
| lang 파일에 없는 번역 키 | 모든 lang 파일에 추가 |
| 잘못된 `@Every` 간격, `@Cron` 일정, 시간대 | |
| private 처리 함수, `@Component` 밖의 처리 함수 | |

### 설정

**Settings → Tools → Kiwi**에서 아이콘, 테스트 버튼, 접기를 끌 수 있습니다. 검사는 **Editor → Inspections → Kiwi**에서
하나씩 끕니다.

### 작성

- `kiwi*.properties`, `.env`, `configuration["…"]`에서 `@Config` 클래스의 키까지 자동 완성합니다.
- `t("…")`에서 번역 키를 자동 완성하고, 호출을 영어 문장으로 접어서 보여 줍니다.
- 라이브 템플릿: `kbot`, `kcomponent`, `kcmd`, `kbtn`, `kevent`, `ktest`
- **New → Kiwi File**은 컴포넌트·명령어·테스트를, **File → New Kiwi Bot…** 은 프로젝트 전체를 만듭니다.

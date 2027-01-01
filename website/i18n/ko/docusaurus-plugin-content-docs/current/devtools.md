# 고치면 다시 시작

끄고 다시 켜는 일을 없애 줍니다. `kiwi-devtools`를 넣으면 코드를 빌드할 때마다 봇이 알아서 다시 시작합니다.

```kotlin title="build.gradle.kts"
runtimeOnly("io.github.kiwiwhale.kiwi:kiwi-devtools:3.3.0")
```

봇을 켠 뒤 빌드하세요. IDE에서 ⌘F9 또는 Ctrl+F9를 누르거나, 다른 터미널에 `./gradlew -t classes`를 켜 두면 됩니다.
봇이 멈추고 같은 프로세스에서 새 클래스로 시작합니다.

- 고친 코드 때문에 시작하지 못하면 알려 주고 다음 수정을 기다립니다.
- jar로 실행하면 동작하지 않습니다.
- `kiwi.devtools=false`로 끕니다.

작업 중 이벤트, 요청, 상호작용을 보려면 `kiwi.debug=true`를 설정하세요.

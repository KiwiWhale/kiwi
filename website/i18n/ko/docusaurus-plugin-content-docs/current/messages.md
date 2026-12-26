# 메시지, 임베드, 마크다운

```kotlin
val card = message {
    content = Markdown.bold("Status")
    embed {
        title = "kiwi"
        description = Markdown.timestamp(Instant.now(), TimestampStyle.RELATIVE)
        color = Colors.KIWI
        field("Servers", "3", inline = true)
    }
    row {
        link("https://github.com/KiwiWhale/kiwi", "Source")
    }
}
```

`Markdown`에는 `bold`, `italic`, `underline`, `strikethrough`, `spoiler`, `code`, `codeBlock`, `quote`, `heading`,
`list`, `link`, `user`, `role`, `channel`, `timestamp`, `escape`가 있습니다.

**멘션은 기본적으로 꺼져 있습니다.** 사용자 입력에 `@everyone`이 있어도 아무도 호출되지 않습니다. 특정 멘션은
`mentionUsers(id)`, `mentionRoles(id)`로 허용하세요. 디스코드 길이 제한은 메시지를 만들 때 검사합니다.

상호작용 밖에서는 `DiscordClient`를 주입받아 `send`, `edit`, `delete`, `react`, `directMessage`, `addRole`,
`removeRole`, `kick`, `ban`, `request`를 사용합니다.

## 파일

```kotlin
val report = message {
    file("chart.png", png)
    embed { image = "attachment://chart.png" }
}
```

`file`에는 바이트, 문자열, `Path`를 넣을 수 있고 답장, 수정, `DiscordClient`에서 모두 동작합니다. 메시지 하나에
파일 10개, 합계 25 MiB까지 담을 수 있습니다. 새 파일을 넣어 메시지를 수정하면 기존 파일은 교체됩니다.
파일을 만드는 데 시간이 걸리면 먼저 `defer()`를 호출하세요.

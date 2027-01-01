# 포럼 채널

누가 포럼에 글을 올렸을 때 코드를 실행하고, 글과 태그를 읽고 바꿉니다. 질문 게시판, 버그 제보, 작업 공간에 씁니다.

## 새 글

`@Post`는 새 글이 올라올 때마다 실행됩니다. 포럼 이름이나 id를 적고, 비워 두면 모든 포럼에서 실행됩니다.

한 사람당 열린 글 두 개 제한과 `/close` 명령어를 가진 워크숍 규칙 전체입니다.

```kotlin
@Component
class Workshop {
    @Post("workshop")
    suspend fun opened(post: ThreadChannel) {
        if (post.forum()!!.openPosts(post.ownerId).size > 2) {
            post.send("글은 두 개까지 열 수 있어요. 하나를 먼저 닫아주세요.")
            post.close()
        }
    }

    @GuildOnly
    @Command("close", "내 글 닫기")
    suspend fun close(context: CommandContext) {
        val post = context.thread()
        if (post == null || post.ownerId != context.user.id) {
            context.reply("자신의 글에서 사용해 주세요.", ephemeral = true)
            return
        }
        context.reply("닫았습니다.")
        post.close()
    }
}
```

할 말은 `close()` 전에 보내세요. 닫은 뒤에 메시지를 보내면 글이 다시 열립니다.
다른 사람의 글을 닫으려면 봇에 스레드 관리 권한이 필요합니다.

## 글

| 함수 | 하는 일 |
|---|---|
| `starter()` | 첫 메시지 |
| `tags()` `tag("Solved")` `untag("Solved")` | 태그를 이름으로 읽고 바꾸기 |
| `close(lock = true)` `reopen()` | 닫기와 다시 열기 |
| `pin()` `unpin()` | 포럼 맨 위에 고정 |
| `forum()` | 글이 속한 포럼 |

## 포럼

| 함수 | 하는 일 |
|---|---|
| `post(name, text, "tag")` | 새 글 쓰기 |
| `openPosts(userId)` | 열린 글 (전체 또는 한 사람) |
| `posts()` | 닫힌 글까지 모든 글을 `Flow`로 |
| `addTag("Solved", emoji = "✅")` `removeTag("Solved")` | 고를 수 있는 태그 관리 |

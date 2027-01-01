# Forum channels

Run code when someone opens a post in a forum, and read or change posts and tags. Useful for help desks, bug
reports and workshops.

## New posts

`@Post` runs for every new post. Name forums by name or id, or leave it empty for all of them.

This is a whole workshop rule, two open posts per person and a `/close` command:

```kotlin
@Component
class Workshop {
    @Post("workshop")
    suspend fun opened(post: ThreadChannel) {
        if (post.forum()!!.openPosts(post.ownerId).size > 2) {
            post.send("You can have two open posts. Close one first.")
            post.close()
        }
    }

    @GuildOnly
    @Command("close", "Close your post")
    suspend fun close(context: CommandContext) {
        val post = context.thread()
        if (post == null || post.ownerId != context.user.id) {
            context.reply("Use this in your own post.", ephemeral = true)
            return
        }
        context.reply("Closed.")
        post.close()
    }
}
```

Say what you have to before `close()`: a message sent afterwards opens the post again.
The bot needs the Manage Threads permission to close other people's posts.

## A post

| Function | Does |
|---|---|
| `starter()` | the first message |
| `tags()` `tag("Solved")` `untag("Solved")` | read and change tags, by name |
| `close(lock = true)` `reopen()` | close and open |
| `pin()` `unpin()` | the post at the top of the forum |
| `forum()` | the forum it is in |

## A forum

| Function | Does |
|---|---|
| `post(name, text, "tag")` | a new post |
| `openPosts(userId)` | open posts, of everyone or one person |
| `posts()` | every post as a `Flow`, closed ones too |
| `addTag("Solved", emoji = "✅")` `removeTag("Solved")` | the tags people can pick |

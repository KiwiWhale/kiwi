# Buttons, menus and modals

```kotlin
@Component
class Polls {
    @Command("poll", "Start a poll")
    fun poll() = message {
        content = "Ready?"
        row {
            button("vote:1:yes", "Yes", ButtonStyle.SUCCESS)
            button("vote:1:no", "No", ButtonStyle.DANGER)
        }
    }

    @Button("vote:{poll}:{choice}")
    suspend fun vote(context: ComponentContext, poll: Int, choice: String) {
        context.reply("You voted $choice on poll $poll.", ephemeral = true)
    }

    @Command("report", "Report a problem")
    suspend fun report(context: CommandContext) = context.showModal("report", "Report") {
        short("title", "Title")
        paragraph("details", "Details", required = false)
    }

    @Modal("report")
    fun submitted(title: String, details: String?) = "Received: $title"
}
```

## Custom ids

`{name}` parts are passed to parameters with the same name. A value cannot contain `:`. Ids are limited to 100
characters.

:::warning
Anyone who can see a message can press its buttons. Put `@RequirePermission` on the button handler too, or use
`@InvokerOnly`.
:::

## Select menus

Use `stringSelect`, `userSelect`, `roleSelect` or `channelSelect` and handle them with `@Select`. Read
`context.values`, `users`, `roles` or `channels`, or take a `values: List<String>` parameter.

## Modals

A modal must be the first response, so call `showModal` before any slow work. Input ids are matched to parameter
names.

## Updating the message

`context.update { }` edits the message the component is on. It replaces content, embeds and components.

## Only the person who asked

```kotlin
@InvokerOnly
@Button("page:{number}")
suspend fun page(context: ComponentContext, number: Int) = context.update { content = "Page $number" }
```

Anyone else gets an ephemeral refusal (`messages.notInvoker`). The owner comes from Discord's interaction
metadata, so you don't need to put a user id in the `custom_id`. A message sent with `DiscordClient.send` has no
owner, so nobody can use an `@InvokerOnly` button on it. Annotated handlers only.

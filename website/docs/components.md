# Buttons, forms and conversations

[Buttons, menus and modals](#components) · [Forms](#forms) · [Asking and waiting](#interactive)

## Buttons, menus and modals {#components}

The things under a message that people can press, and the pop-up windows with inputs. Each has an id you choose;
the function annotated with that id is called when it is used.

### A first example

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

### Custom ids

`{name}` parts are passed to parameters with the same name. A value cannot contain `:`. Ids are limited to 100
characters.

:::warning
Anyone who can see a message can press its buttons. Put `@RequirePermission` on the button handler too, or use
`@InvokerOnly`.
:::

### Buttons that carry data

Give `button` a data class instead of an ID. The `@Button` without an ID that takes the class hears the click.

```kotlin
data class Vote(val pollId: Int, val choice: Int)

row { button(Vote(pollId = 12, choice = 1), "Yes") }

@Button
suspend fun vote(context: ComponentContext, vote: Vote) = context.update { content = "Voted ${vote.choice}" }
```

- Properties: `String`, numbers, `Boolean`, `Duration`, enums and value classes, each may be nullable. `:` is fine here.
- The whole ID is still limited to 100 characters, so carry ids, not text.
- A `data object` makes a button without values.
- For a menu, `customId(data)` gives the ID and `@Select` takes the class. Tests use it too: `click(customId(Vote(12, 1)))`.
- The class name is part of the ID. Renaming it leaves the buttons already sent without a handler.

### Asking for an enum

```kotlin
enum class Color { RED, DARK_BLUE }

val color = context.choose<Color>("Which color?") ?: return
```

### Select menus

Use `stringSelect`, `userSelect`, `roleSelect` or `channelSelect` and handle them with `@Select`. Read
`context.values`, `users`, `roles` or `channels`, or take a `values: List<String>` parameter.

### Modals

A modal must be the first response, so call `showModal` before any slow work. Input ids are matched to parameter
names.

### Updating the message

`context.update { }` edits the message the component is on. It replaces content, embeds and components.

### Only the person who asked

```kotlin
@InvokerOnly
@Button("page:{number}")
suspend fun page(context: ComponentContext, number: Int) = context.update { content = "Page $number" }
```

Anyone else gets an ephemeral refusal (`messages.notInvoker`). The owner comes from Discord's interaction
metadata, so you don't need to put a user id in the `custom_id`. A message sent with `DiscordClient.send` has no
owner, so nobody can use an `@InvokerOnly` button on it. Annotated handlers only.

### Layouts (Components V2)

Arrange a message with containers and sections.

```kotlin
val card = message {
    container(accent = Colors.KIWI) {
        text("## Title")
        section("Text beside a button") { button("more", "More") }
        separator()
        gallery("attachment://chart.png")
        fileCard("report.txt")
    }
    file("chart.png", png)
    file("report.txt", "ok")
}
```

A `section` takes one to three texts and either a `thumbnail` or one button. A message using these cannot have
`content` or embeds, and attached files only show through `gallery`, `section` or `fileCard`. The limits are 40
components and 4000 characters per message. When editing a layout message, use `text()` rather than `content`.

### Collapsibles and overflow menus

```kotlin
message {
    collapsible {
        item("Rules", expanded = true) { text("Be kind") }
        item("Moderation", description = "For staff") {
            section("Kiwi") {
                overflow {
                    item("warn", "Warn")
                    item("kick", "Kick", danger = true)
                    link("https://discord.com/safety", "Safety center")
                }
            }
        }
    }
    section("A small picture", thumbnail = "https://example.com/a.png", thumbnailSize = ThumbnailSize.SMALL)
}
```

- A `collapsible` has 1 to 10 items. Discord opens and closes them without asking the bot. An item holds rows,
  sections, texts, galleries, files and separators, and a collapsible can't be inside another.
- An `overflow` menu goes in a `row` or is the accessory of a `section`. It has 1 to 8 items, which `group("label")`
  can gather. A click on an item reaches the same `@Button` function a button with that id would, including ones
  that take a data class. In a test, use `pick("kick")`.
- A message with either is a Components V2 message, so it can't have `content` or embeds.
- A `section` thumbnail can be `LARGE_RESPONSIVE` (Discord's default), `LARGE`, `MEDIUM_RESPONSIVE`, `MEDIUM` or `SMALL`.

### Image formats

`avatarUrl`, `iconUrl` and `bannerUrl` give PNG, or GIF for a moving image. Ask for another one with
`user.avatarUrl(ImageFormat.AVIF)`. WebP and AVIF keep the animation.

### Emojis

`button`, `link` and select `option` take `emoji`, either a Unicode emoji or `<:name:id>`.
A button with an emoji may have an empty label.

### Modal fields

Besides `short` and `paragraph`: `select`, `userSelect`, `roleSelect`, `channelSelect`, `mentionableSelect`,
`files`, `radio`, `checkboxes`, `checkbox`, `color` and `text`. Parameters are filled by field id.

```kotlin
@Component
class Report {
    @Command("bug", "Report a bug")
    suspend fun bug(context: CommandContext) = context.showModal("bug", "Bug report") {
        select("area", "Where") {
            option("chat", "Chat", emoji = "💬")
            option("voice", "Voice", emoji = "🔊")
        }
        radio("severity", "How bad") {
            option("low", "Minor")
            option("high", "Serious")
        }
        files("shots", "Screenshots", max = 3, required = false, types = listOf("image"))
        checkbox("contact", "You may contact me")
    }

    @Modal("bug")
    fun submitted(area: List<String>, severity: String, shots: List<Attachment>, contact: Boolean) =
        "${area.first()} / $severity / ${shots.size} / $contact"
}
```

### Polls

```kotlin
@Component
class Lunch {
    @Command("lunch", "Vote for lunch")
    fun lunch() = message {
        poll("Lunch?", duration = 2.hours, multiple = true) {
            answer("Ramen", "🍜")
            answer("Pizza", "🍕")
        }
    }
}
```

`PollVoteAdd` reports votes, and `client.endPoll` closes one early.

## Forms {#forms}

Ask for several values at once in a pop-up window. You describe what you want as a data class; kiwi draws the
inputs, checks what was typed and hands you the object. No ids, no parsing.

```kotlin
enum class Reason { SPAM, ABUSE, OTHER }

data class Report(
    val title: String,
    @Field("What happened", long = true) val detail: String?,
    val reason: Reason = Reason.OTHER,
)

@Command("report", "Report something")
suspend fun report(context: CommandContext) {
    val report = context.form<Report>("Report") ?: return
    context.reply("Got ${report.title} (${report.reason})", ephemeral = true)
}
```

| Property | Input |
|---|---|
| `String`, `Int`, `Long`, `Double` | Text field, `long = true` for a text area |
| `Duration` | Text field, typed as `10m` or `1h 30m` |
| `List`, `Set` of text, numbers, durations or enums | Text field, values separated by commas |
| `Boolean` | Checkbox |
| enum | Radio group up to 10 values, a menu up to 25 |
| `User`, `Role`, `Channel` | A picker |
| `Attachment` | A file upload |
| `Color` | Discord's color picker. `color.rgb` is the number an embed takes, `@Default("#9BD33F")` fills it |

- A nullable property, or one with a default, may be left empty.
- `@Range` and `@Length` check what was typed. When a value doesn't fit, the user is told and `form` returns null. Change the text with `kiwi.invalidField` in a lang file.
- `context.form("Edit", report)` fills the inputs with an existing object.
- A form has 1 to 25 properties. A modal holds five, so a longer form continues in another one (see below).
- It has to be the first response, so call it before replying, deferring or slow work, and not after `@Confirm`.

### Long forms

With more than five properties, kiwi asks five at a time, in the order they are written. Discord can't open a modal
straight from another, so a private **Continue** button leads to the next one, and the title shows `(1/2)`.

- Nothing is returned or remembered until the last page is sent.
- A modal that was closed by mistake opens again from the same button.
- The button's text is `kiwi.next` in your [translations](messages.md#translations).

### Checking a form in a test

A form class is only read when someone opens it. `checkForm` reads it earlier, and fails for a type that can't be asked
for, or an `@Options` or `{name}` that no function answers to:

```kotlin
@Test
fun formsCanBeShown() = kiwiTest<MyBot> {
    bot.checkForm<Order>()
}
```

### Choices at runtime, and memory

```kotlin
@Component
class Shop {
    @Options("fruits")
    fun fruits() = listOf("kiwi", "mango")
}

@Remember
data class Order(
    @Options("fruits") val fruit: String,
    val memo: String?,
)
```

- `@Options` shows what the function of that name returns as a menu (25 at most). The function may take a `User` and a `Member?`, and may be `suspend`.
- `@Remember` fills in what was sent last time: every input when on the class, one when on a property. It is saved per user in the [store](store); `context.forgetForm<Order>()` drops it.
- An object you pass wins, then the remembered value, then `@Default`.
- `@Placeholder` also works on menus (User, Role, Channel, `@Options`, enums).
- For values such as `{coins}` in texts, see [variables](messages.md#variables).

### Prefilled inputs

```kotlin
data class Profile(
    @Default("{name}") val nickname: String,
    @Default("AAA") val code: String?,
)
```

The text that is already in the input when the form opens. `{name}` is the user's name in this server, `{username}` the account name and `{id}` the user's id. It works on text and number inputs, and an object passed to `context.form("Edit", profile)` wins over it.

### Placeholders

```kotlin
data class Profile(
    @Placeholder("Tell us your name") val name: String,
    val bio: String?,
)
```

The grey text in an empty input. Without it kiwi writes one from the label, adding `(optional)` where the property is nullable or has a default. Change the automatic text with `kiwi.placeholder` and `kiwi.placeholderOptional` (`{field}`) in a lang file.

### Picking people and files

```kotlin
data class Punish(
    val target: User,
    val role: Role?,
    @ChannelTypes(ChannelType.TEXT) val channel: Channel?,
    val proof: Attachment?,
)

val punish = context.form<Punish>("Punish") ?: return
```

Pickers always start empty, also when you pass an existing object to edit.

## Asking and waiting {#interactive}

Sometimes a command has to ask something before it can go on: "are you sure?", "which one?", "next page". With
coroutines you ask in the middle of the function and the answer is the return value.

### Confirm and pages

```kotlin
@Command("reset", "Reset your data")
suspend fun reset(context: CommandContext) {
    if (!context.confirm("Really reset?")) return
    context.reply("Done.")
}

@Command("rules", "Server rules")
suspend fun rules(context: CommandContext) = context.paginate(listOf(
    embed { title = "1. Be kind" },
    embed { title = "2. No spam" },
))
```

`confirm` shows two buttons and returns `false` if the user cancels or doesn't answer in 30 seconds. `paginate` adds
previous and next buttons and removes them after two minutes. Only the person who ran the command can use them.

### Your own buttons

```kotlin
val click = context.awaitComponent("red", "blue") {
    context.reply {
        content = "Pick a color"
        row {
            button("red", "Red")
            button("blue", "Blue")
        }
    }
}
click?.update { content = "You picked ${click.customId}." }
```

The match is by id, user and channel, so use unique ids if a command can run twice at once.

### Events

```kotlin
val answer = bot.awaitEvent<MessageCreate> { it.message.channelId == channelId }
```

Inject `DiscordBot` for `bot`. Waiting adds no intents, so enable them yourself (`intents += Intent.GUILD_MESSAGES`).
Waits are lost when the bot restarts; use `@Button` for buttons that must keep working.

### Messages, reactions and streams

```kotlin
val answer = bot.awaitMessage(channelId, userId) ?: return "Too slow."
val reaction = bot.awaitReaction(messageId)

bot.events<MessageCreate>().filter { it.message.channelId == channelId }.take(3).collect { }
```

### Pages that open from a public message

`updateOrReply` answers a click on a public message privately, and then turns the pages in place.

```kotlin
@Button("help:{page}")
suspend fun help(context: ComponentContext, page: Int) =
    context.updateOrReply(helpPage(page))   // helpPage returns a message with ephemeral = true
```

### Asking in the chat

```kotlin
@Command("age", "Tell me your age")
suspend fun age(context: CommandContext) {
    val age = context.ask("How old are you?", retry = "A number, please.") { it.toIntOrNull() } ?: return
    context.reply("$age, noted.")
}
```

`ask` waits for this user's next message in the channel, and gives null after a minute. In a server it needs
`Intent.GUILD_MESSAGES` and `Intent.MESSAGE_CONTENT`. The second is privileged: switch it on in the Developer Portal.

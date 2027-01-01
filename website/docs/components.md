# Buttons, menus and modals

The things under a message that people can press, and the pop-up windows with inputs. Each has an id you choose;
the function annotated with that id is called when it is used.

## A first example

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

## Buttons that carry data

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

## Asking for an enum

```kotlin
enum class Color { RED, DARK_BLUE }

val color = context.choose<Color>("Which color?") ?: return
```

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

## Layouts (Components V2)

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

## Collapsibles and overflow menus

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

## Image formats

`avatarUrl`, `iconUrl` and `bannerUrl` give PNG, or GIF for a moving image. Ask for another one with
`user.avatarUrl(ImageFormat.AVIF)`. WebP and AVIF keep the animation.

## Emojis

`button`, `link` and select `option` take `emoji`, either a Unicode emoji or `<:name:id>`.
A button with an emoji may have an empty label.

## Modal fields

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

## Polls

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

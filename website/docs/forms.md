# Forms

A class is the form. Each constructor property becomes an input of a modal, and you get the object back.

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
| `Boolean` | Checkbox |
| enum | Radio group up to 10 values, a menu up to 25 |
| `User`, `Role`, `Channel` | A picker |
| `Attachment` | A file upload |

- A nullable property, or one with a default, may be left empty.
- `@Range` and `@Length` check what was typed. When a value doesn't fit, the user is told and `form` returns null. Change the text with `kiwi.invalidField` in a lang file.
- `context.form("Edit", report)` fills the inputs with an existing object.
- A form has 1 to 5 properties, which is Discord's limit for a modal.
- It has to be the first response, so call it before replying, deferring or slow work, and not after `@Confirm`.

## Prefilled inputs

```kotlin
data class Profile(
    @Default("{name}") val nickname: String,
    @Default("AAA") val code: String?,
)
```

The text that is already in the input when the form opens. `{name}` is the user's name in this server, `{username}` the account name and `{id}` the user's id. It works on text and number inputs, and an object passed to `context.form("Edit", profile)` wins over it.

## Placeholders

```kotlin
data class Profile(
    @Placeholder("Tell us your name") val name: String,
    val bio: String?,
)
```

The grey text in an empty input. Without it kiwi writes one from the label, adding `(optional)` where the property is nullable or has a default. Change the automatic text with `kiwi.placeholder` and `kiwi.placeholderOptional` (`{field}`) in a lang file.

## Picking people and files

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

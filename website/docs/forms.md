# Forms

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

## Long forms

With more than five properties, kiwi asks five at a time, in the order they are written. Discord can't open a modal
straight from another, so a private **Continue** button leads to the next one, and the title shows `(1/2)`.

- Nothing is returned or remembered until the last page is sent.
- A modal that was closed by mistake opens again from the same button.
- The button's text is `kiwi.next` in your [translations](translations).

## Checking a form in a test

A form class is only read when someone opens it. `checkForm` reads it earlier, and fails for a type that can't be asked
for, or an `@Options` or `{name}` that no function answers to:

```kotlin
@Test
fun formsCanBeShown() = kiwiTest<MyBot> {
    bot.checkForm<Order>()
}
```

## Choices at runtime, and memory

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
- For values such as `{coins}` in texts, see [variables](variables).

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

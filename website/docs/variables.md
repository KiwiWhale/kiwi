# Variables in texts

Write `{coins}` in a text and have the number of the person reading it filled in. Handy for texts that are not
built in code: form hints, lang files, and messages an admin wrote.

```kotlin
@Component
class Economy(private val store: Store) {
    @Variable("coins")
    fun coins(user: User) = store.getInt("coins.${user.id}")
}
```

```kotlin
data class Bet(
    @Default("{coins}") val amount: Int,
    @Placeholder("{name}, {coins}") val memo: String?,
)
```

| Built in | Value |
|---|---|
| `{name}` | the user's name in this server |
| `{username}` | the account name |
| `{id}` | the user's id |
| `{server}` | the server's name |

A `@Variable` function may take a `User` and a `Member?`, and may be `suspend`.

## Where they are filled in

- `@Placeholder`, `@Default` and the title of a form
- texts you fill yourself, and lang files read with `translate`

```kotlin
context.reply(context.fill("{name}: {coins}"))
context.reply(context.translate("wallet"))
```

In a panel there is no user: inject `Variables` and call `variables.fill(text, guildId = guildId)`.

:::caution

Fill only texts that you wrote. A value is inserted once and never filled again, but filling a message that a user typed would let them read your variables.

:::

A form has to open within 3 seconds, so keep these functions quick.

## Speed

Discord gives a form three seconds to open. A `@Variable` or `@Options` function still running after about 1.5 seconds
is left behind: its text stays empty, or its menu counts as having no choices, and a warning names the function. Cache
what takes long to read. Elsewhere, such as in `context.fill`, kiwi waits.

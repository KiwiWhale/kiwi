# Reading old messages

Two ways to get at what was said before your bot looked: **search** finds messages across a server by text, author
or attachment; **history** walks back through one channel.

## Message search

```kotlin
val found = client.searchMessages(guildId) {
    content = "release"
    has += SearchHas.LINK
    authorTypes += SearchAuthor.USER
    after = Instant.now().minus(30, ChronoUnit.DAYS)
}
```

A page holds up to 25 messages, and `searchMessagesFlow` walks through all of them, up to the 10,000 Discord can
reach. It needs `READ_MESSAGE_HISTORY` and the `MESSAGE_CONTENT` intent. While Discord is still indexing a server,
kiwi waits and tries again.

## History and lists

Long lists are a `Flow`, so you take only what you need and kiwi asks for one page at a time.

```kotlin
client.historyFlow(channelId).take(500).collect { }
client.membersFlow(guildId).count()
client.purge(channelId, 300) { it.author?.bot == true }
```

`bansFlow`, `auditLogFlow`, `reactionUsersFlow`, `eventUsersFlow` and `archivedThreadsFlow` work the same way.
`purge` leaves messages older than 14 days, which Discord cannot delete in bulk.

# 지난 메시지 읽기

이미 지나간 메시지를 가져오는 방법은 두 가지입니다. **검색**은 글, 작성자, 첨부로 서버 전체에서 찾고, **기록**은 채널
하나를 거슬러 올라갑니다.

## 메시지 검색

```kotlin
val found = client.searchMessages(guildId) {
    content = "릴리즈"
    has += SearchHas.LINK
    authorTypes += SearchAuthor.USER
    after = Instant.now().minus(30, ChronoUnit.DAYS)
}
```

한 페이지는 최대 25개이며, `searchMessagesFlow`는 디스코드가 닿을 수 있는 10,000개까지 모두 훑습니다.
`READ_MESSAGE_HISTORY` 권한과 `MESSAGE_CONTENT` 인텐트가 필요합니다. 디스코드가 서버를 색인하는 중이면
kiwi가 기다렸다가 다시 시도합니다.

## 기록과 목록

긴 목록은 `Flow`라서 필요한 만큼만 가져오고, kiwi는 한 페이지씩 요청합니다.

```kotlin
client.historyFlow(channelId).take(500).collect { }
client.membersFlow(guildId).count()
client.purge(channelId, 300) { it.author?.bot == true }
```

`bansFlow`, `auditLogFlow`, `reactionUsersFlow`, `eventUsersFlow`, `archivedThreadsFlow`도 같은 방식입니다.
`purge`는 14일이 지난 메시지는 남깁니다. 디스코드가 일괄 삭제를 허용하지 않기 때문입니다.

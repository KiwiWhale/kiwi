# Limitations

- No voice (playing or recording audio). Discord requires end-to-end encrypted voice, which needs native code.
- Stickers can't be uploaded and soundboard sounds can't be managed
- Rarely used endpoints have no helper; use `DiscordClient.request`
- Messages are not cached
- Cooldowns and the cache are not shared between processes
- Shards run in one process
- No gateway compression

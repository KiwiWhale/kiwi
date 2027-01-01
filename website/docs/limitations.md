# What kiwi does not do

- Voice needs Java 22 or newer and the libdave library. There is no video or screen sharing.
- Voice plays Opus. Other formats need ffmpeg, and there is no volume or effect control in `play`.
- Endpoints without a helper are called with `DiscordClient.request`.
- Cooldowns, locks and the cache are not shared between processes. See [splitting shards](scaling).
- It has not been run on very large bots yet.

# Large bots and monitoring

Two things you need once a bot grows: running it as several processes, and knowing from outside whether it is
healthy. Small bots can skip the first part.

## Splitting shards over processes

kiwi starts the number of shards Discord recommends, all in one process. For a large bot, give each process the total
and the shards it runs:

```properties title="kiwi.properties"
discord.shards=8
discord.shardIds=0-3
```

The second process gets `discord.shardIds=4-7`, for example as `DISCORD_SHARD_IDS=4-7`. In a test or a small script
the same settings are `shards` and `shardIds` in the `kiwi<MyBot> { }` block.

| What | Which process does it |
|---|---|
| Events, commands and buttons of a server | The one that runs the server's shard |
| Direct messages and command registration | The one with shard 0 |
| Panels | The one that runs the panel's server |
| `@Task` | The process that added it |
| `@Every` and `@Cron` | Every process |

For work that should happen once, check `isPrimary`:

```kotlin
@Every("1h")
suspend fun cleanUp() {
    if (!bot.isPrimary) return
    // ...
}
```

- `bot.cache` and `bot.guildCount` only cover the servers of this process.
- Cooldowns are kept in each process.
- Processes may share a [database store](store). They must not share a store file.
- A process without shard 0 keeps its tasks under its lowest shard number. Change how shards are divided only when none are
  waiting.
- If processes start at the same moment, Discord may refuse some shards at first. They try again.

## Health and metrics

Set a port to serve two addresses:

```properties title="kiwi.properties"
kiwi.metrics.port=9100
```

| Address | Answer |
|---|---|
| `/health` | 200 when started and every shard is connected, 503 otherwise, with one line for each check |
| `/metrics` | Counters in the Prometheus text format |

It listens on `127.0.0.1`. Neither address asks who is reading, so set `kiwi.metrics.host` to something else only
inside a private network.

kiwi counts `kiwi_interactions_total` by type, name and outcome (`ok`, `refused` or `error`), times them in
`kiwi_interaction_seconds`, and reports `kiwi_guilds` and `kiwi_gateway_latency_seconds`. Add your own:

```kotlin
@Component
class Shop(private val metrics: Metrics) {
    @Command("buy", "Buy something")
    fun buy(): String {
        metrics.count("shop_sales_total", "item" to "apple")
        return "Sold"
    }

    @OnStart
    fun watch() = metrics.check("stock") { true }
}
```

## ETF

`discord.etf=true` talks to the gateway in Erlang's binary format, which is smaller than JSON. Nothing else changes.

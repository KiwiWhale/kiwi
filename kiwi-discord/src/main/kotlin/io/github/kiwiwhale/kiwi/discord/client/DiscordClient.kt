package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.Intent
import io.github.kiwiwhale.kiwi.time.KiwiTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import io.github.kiwiwhale.kiwi.discord.cache.Cache
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import io.github.kiwiwhale.kiwi.discord.interaction.Waiters
import io.github.kiwiwhale.kiwi.discord.settings.GuildSettings
import io.github.kiwiwhale.kiwi.discord.variable.Variables
import io.github.kiwiwhale.kiwi.i18n.Translations
import io.github.kiwiwhale.kiwi.store.Store
import kotlinx.serialization.json.JsonElement

/** REST actions. Inject it into any component. `reason` shows up in the server's audit log. */
class DiscordClient internal constructor(internal val rest: RestClient) :
    ApplicationApi,
    GuildApi,
    MemberApi,
    ModerationApi,
    RoleApi,
    ExpressionApi,
    TemplateApi,
    ChannelApi,
    StageApi,
    EventApi,
    AutoModApi,
    InviteApi,
    MonetizationApi,
    SearchApi,
    ThreadApi,
    WebhookApi,
    MessageApi,
    ReactionApi,
    DirectMessageApi,
    PollApi {
    // The bot gives its own, which ends when it stops.
    @Volatile
    internal var later: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    internal var applicationId = ""

    internal lateinit var translations: Translations

    /** The main bot's cache, where it has one. */
    internal var cache: Cache? = null

    @PublishedApi
    internal lateinit var guildSettings: GuildSettings

    internal lateinit var variables: Variables

    internal lateinit var store: Store

    internal var time: KiwiTime = KiwiTime.System
    internal val directReplies = Waiters<Message> { time }
    internal val channelReplies = Waiters<Message> { time }
    internal var intents: Set<Intent> = emptySet()

    /** Any endpoint that has no helper yet. */
    suspend fun request(method: String, path: String, body: JsonElement? = null): JsonElement? =
        rest.request(method, path, body)
}

package io.github.kiwiwhale.kiwi.discord.bot

/** Texts shown to users. Change them to localise the bot. */
class BotMessages {
    var error: String = "Something went wrong."
    var missingPermission: String = "You do not have permission to use this."
    var guildOnly: String = "This can only be used in a server."
    var cooldown: (secondsLeft: Long) -> String = { "Try again in ${it}s." }
    var unknown: String = "This action is no longer available."
    var notInvoker: String = "Only the person who ran the command can use this."
    var notOwner: String = "Only the bot owner can use this."
    var missingBotPermission: (permissions: String) -> String = { "I need these permissions first: $it" }
    var voiceChannel: String = "Join my voice channel first."
    var timeout: String = "That took too long, so it was stopped."
    var busy: String = "Still working on your last one."
    var usage: (usage: String) -> String = { "Usage: $it" }
}

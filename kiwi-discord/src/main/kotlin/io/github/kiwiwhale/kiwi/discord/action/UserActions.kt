package io.github.kiwiwhale.kiwi.discord.action

import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage

suspend fun User.directMessage(text: String): Message = currentClient().directMessage(id, text)

suspend fun User.directMessage(message: OutgoingMessage): Message = currentClient().directMessage(id, message)

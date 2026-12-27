package io.github.kiwiwhale.kiwi.discord.command

import kotlinx.serialization.json.*

private fun JsonObjectBuilder.localizations(localized: List<Localization>, description: Boolean = true) {
    val names = localized.filter { it.name.isNotEmpty() }
    if (names.isNotEmpty()) putJsonObject("name_localizations") { names.forEach { put(it.locale, it.name) } }
    val descriptions = localized.filter { description && it.description.isNotEmpty() }
    if (descriptions.isNotEmpty()) putJsonObject("description_localizations") {
        descriptions.forEach { put(it.locale, it.description) }
    }
}

private fun optionJson(option: CommandOption<*>) = buildJsonObject {
    put("type", option.kind.type.code)
    put("name", option.name)
    put("description", option.description.ifBlank { option.name }.take(100))
    put("required", option.required)
    localizations(option.localized)
    if (option.channelTypes.isNotEmpty()) putJsonArray("channel_types") {
        option.channelTypes.forEach { add(JsonPrimitive(it.code)) }
    }
    when (option.kind) {
        ValueKind.STRING -> {
            option.min?.let { put("min_length", it) }
            option.max?.let { put("max_length", it) }
        }
        ValueKind.INT -> {
            put("min_value", option.min ?: Int.MIN_VALUE.toLong())
            put("max_value", option.max ?: Int.MAX_VALUE.toLong())
        }
        else -> {
            option.min?.let { put("min_value", it) }
            option.max?.let { put("max_value", it) }
        }
    }
    if (option.completer != null) put("autocomplete", true)
    else if (option.choices.isNotEmpty()) putJsonArray("choices") {
        option.choices.forEach {
            addJsonObject {
                put("name", it.name)
                put("value", it.value)
            }
        }
    }
}

private fun options(command: CommandDefinition): List<JsonObject> =
    command.options.sortedByDescending { it.required }.map(::optionJson)

internal fun registrationPayload(commands: List<CommandDefinition>, global: Boolean): List<JsonObject> =
    commands.groupBy { it.type to (if (it.type == 1) it.name.substringBefore(' ') else it.name) }
        .map { [key, group] ->
            val [type, name] = key
            val leaf = group.singleOrNull { it.name == name }
            buildJsonObject {
                put("type", type)
                put("name", name)
                localizations(leaf?.localized.orEmpty(), description = type == 1)
                if (type == 1) {
                    put("description", leaf?.description ?: "$name commands")
                    putJsonArray("options") {
                        if (leaf != null) options(leaf).forEach { add(it) }
                        else group.groupBy { it.name.split(' ')[1] }.forEach { [second, children] ->
                            add(subcommand(second, children))
                        }
                    }
                }
                val permissions = group.map { it.guards.permissions }.distinct().singleOrNull().orEmpty()
                if (permissions.isNotEmpty()) {
                    put("default_member_permissions", permissions.fold(0L) { all, p -> all or p.bit }.toString())
                }
                if (global) {
                    val guildOnly = group.all { it.guards.guildOnly || it.guards.permissions.isNotEmpty() }
                    putJsonArray("contexts") {
                        (if (guildOnly) listOf(0) else listOf(0, 1, 2)).forEach { add(JsonPrimitive(it)) }
                    }
                    if (group.any { it.userInstall }) putJsonArray("integration_types") {
                        add(JsonPrimitive(0))
                        add(JsonPrimitive(1))
                    }
                }
            }
        }

private fun subcommand(name: String, children: List<CommandDefinition>): JsonObject = buildJsonObject {
    val direct = children.singleOrNull { it.name.split(' ').size == 2 }
    put("type", if (direct != null) 1 else 2)
    put("name", name)
    put("description", direct?.description ?: "$name commands")
    localizations(direct?.localized.orEmpty())
    putJsonArray("options") {
        if (direct != null) options(direct).forEach { add(it) }
        else children.forEach { child ->
            addJsonObject {
                put("type", 1)
                put("name", child.name.split(' ')[2])
                put("description", child.description)
                localizations(child.localized)
                putJsonArray("options") { options(child).forEach { add(it) } }
            }
        }
    }
}

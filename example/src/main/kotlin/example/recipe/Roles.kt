package example.recipe

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Profile
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Ephemeral
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.message.message

@Profile("recipes")
@Component
class Roles(private val client: DiscordClient) {
    @Command("rolebutton", "A button that gives or takes a role")
    @RequirePermission(Permission.MANAGE_ROLES)
    fun post(role: Role) = message {
        content = "Press to get or drop <@&${role.id}>."
        row { button("role:${role.id}", role.name) }
    }

    @Ephemeral
    @Button("role:{id}")
    suspend fun toggle(context: ComponentContext, id: String): String? {
        val guild = context.guildId ?: return null
        val member = context.member ?: return null
        return if (id in member.roleIds) {
            client.removeRole(guild, context.user.id, id)
            "Removed <@&$id>."
        } else {
            client.addRole(guild, context.user.id, id)
            "You now have <@&$id>."
        }
    }
}

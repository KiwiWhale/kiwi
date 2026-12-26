package example

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.Configuration
import io.github.kiwiwhale.kiwi.OnStart
import io.github.kiwiwhale.kiwi.data.Database
import io.github.kiwiwhale.kiwi.discord.Command
import io.github.kiwiwhale.kiwi.discord.CommandContext
import io.github.kiwiwhale.kiwi.discord.Ephemeral
import io.github.kiwiwhale.kiwi.discord.Length
import io.github.kiwiwhale.kiwi.discord.Markdown
import io.github.kiwiwhale.kiwi.discord.Option

private const val HINT = "Set database.url in kiwi.properties to use notes."

@Component
class NoteCommands(private val database: Database, private val configuration: Configuration) {
    private val enabled get() = configuration["database.url"] != null

    @OnStart
    suspend fun createTable() {
        if (enabled) database.execute("CREATE TABLE IF NOT EXISTS notes (user_id TEXT NOT NULL, text TEXT NOT NULL)")
    }

    @Ephemeral
    @Command("note", "Save a note")
    suspend fun note(context: CommandContext, @Length(max = 200) @Option("What to remember") text: String): String {
        if (!enabled) return HINT
        database.execute("INSERT INTO notes (user_id, text) VALUES (?, ?)", context.user.id, text)
        return "Saved."
    }

    @Ephemeral
    @Command("notes", "Show your notes")
    suspend fun notes(context: CommandContext): String {
        if (!enabled) return HINT
        val notes = database.query("SELECT text FROM notes WHERE user_id = ? LIMIT 8", context.user.id) {
            it.string("text")
        }
        if (notes.isEmpty()) return "You have no notes."
        return notes.joinToString("\n") { "- " + Markdown.escape(it) }
    }
}

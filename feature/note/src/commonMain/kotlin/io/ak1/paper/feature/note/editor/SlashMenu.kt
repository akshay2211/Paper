package io.ak1.paper.feature.note.editor

/**
 * Slash (/) command menu: the discoverable face of the markdown shortcuts.
 * Typing '/' at the start of a line (or after whitespace) in a text block
 * opens a cursor-anchored menu; the query after the slash filters it. Picking
 * a command strips the "/query" text and runs an existing editor operation —
 * the menu itself owns no document state.
 */

/** The "/query" trigger inside a block: [start] is the slash's index. */
data class SlashSpan(val start: Int, val query: String)

/**
 * Trigger ending at [cursor] in [plain], or null. The slash must sit at the
 * text start or after whitespace (so URLs like "https://…" never trigger),
 * and the query runs slash→cursor with no whitespace — a space dismisses.
 */
internal fun slashSpanAt(plain: String, cursor: Int): SlashSpan? {
    if (cursor <= 0 || cursor > plain.length) return null
    val slash = plain.lastIndexOf('/', cursor - 1)
    if (slash < 0) return null
    if (slash > 0 && !plain[slash - 1].isWhitespace()) return null
    val query = plain.substring(slash + 1, cursor)
    if (query.length > 24 || query.any { it.isWhitespace() }) return null
    return SlashSpan(slash, query)
}

internal enum class SlashCommandId {
    TODO, BULLET, NUMBERED, HEADING1, HEADING2, QUOTE, CODE, DIVIDER, PAGE, DOODLE, IMAGE,
}

internal class SlashCommand(
    val id: SlashCommandId,
    val glyph: String,
    val label: String,
    val aliases: List<String> = emptyList(),
)

internal val SlashCommands: List<SlashCommand> = listOf(
    SlashCommand(SlashCommandId.PAGE, "📄", "Page", listOf("sub", "nested")),
    SlashCommand(SlashCommandId.TODO, "☑", "To-do", listOf("todo", "check", "task")),
    SlashCommand(SlashCommandId.BULLET, "•", "Bullet list", listOf("ul", "list")),
    SlashCommand(SlashCommandId.NUMBERED, "1.", "Numbered list", listOf("ol", "ordered")),
    SlashCommand(SlashCommandId.HEADING1, "H1", "Heading 1", listOf("h1", "title")),
    SlashCommand(SlashCommandId.HEADING2, "H2", "Heading 2", listOf("h2", "subtitle")),
    SlashCommand(SlashCommandId.QUOTE, "❝", "Quote", listOf("blockquote")),
    SlashCommand(SlashCommandId.CODE, "{ }", "Code block", listOf("codeblock", "snippet")),
    SlashCommand(SlashCommandId.DIVIDER, "―", "Divider", listOf("hr", "line", "separator")),
    SlashCommand(SlashCommandId.DOODLE, "✎", "Doodle", listOf("draw", "sketch")),
    SlashCommand(SlashCommandId.IMAGE, "🖼", "Image", listOf("photo", "picture")),
)

internal fun filterSlashCommands(query: String): List<SlashCommand> {
    if (query.isEmpty()) return SlashCommands
    val q = query.lowercase()
    // prefix matches first (label, then alias), substring matches after
    val prefix = SlashCommands.filter { c ->
        c.label.lowercase().startsWith(q) || c.aliases.any { it.startsWith(q) }
    }
    val contains = SlashCommands.filter { c ->
        c !in prefix && c.label.lowercase().contains(q)
    }
    return prefix + contains
}

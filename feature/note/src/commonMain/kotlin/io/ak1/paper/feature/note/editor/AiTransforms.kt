package io.ak1.paper.feature.note.editor

/**
 * The editor's AI transforms. Each is one FAST-tier completion over the
 * note's derived markdown; results are previewed in a sheet and applied as
 * real blocks — AI never silently mutates a note.
 */
enum class AiTransformKind(val label: String, val applyLabel: String) {
    SUMMARIZE("Summarize", "Insert summary"),
    ACTION_ITEMS("Action items", "Add to-dos"),
    TITLE("Suggest title", "Apply title"),
}

/** Sentinel the action-items prompt uses for "nothing actionable here". */
internal const val AI_NONE = "NONE"

internal fun systemPromptFor(kind: AiTransformKind): String = when (kind) {
    AiTransformKind.SUMMARIZE ->
        "Summarize the user's note in 2-4 short sentences. " +
            "Reply with the summary only — no preamble, no headings, no bullet points."
    AiTransformKind.ACTION_ITEMS ->
        "Extract the concrete action items from the user's note. " +
            "Reply with one action per line in imperative phrasing — no bullets, no numbering, " +
            "no commentary, at most 10 lines. If there are no action items, reply with exactly: $AI_NONE"
    AiTransformKind.TITLE ->
        "Suggest a concise title of at most 8 words for the user's note. " +
            "Reply with the title only — no quotes, no trailing punctuation."
}

internal fun maxTokensFor(kind: AiTransformKind): Int = when (kind) {
    AiTransformKind.TITLE -> 64
    else -> 400
}

/**
 * Model output → to-do lines. Strips any bullet/number/checkbox decoration the
 * model added despite instructions; drops blanks and the NONE sentinel.
 */
internal fun parseActionItems(text: String): List<String> =
    text.lines()
        .map { line ->
            line.trim()
                .trimStart('-', '*', '•')
                .removePrefix("[ ]").removePrefix("[x]")
                .let { stripped ->
                    // "1. Buy milk" / "2) Call Sam" — drop a leading list ordinal only
                    val ordinal = Regex("^\\d{1,2}[.)]\\s+")
                    ordinal.replaceFirst(stripped.trim(), "")
                }
                .trim()
        }
        .filter { it.isNotEmpty() && !it.equals(AI_NONE, ignoreCase = true) }
        .take(10)

/** Model output → a single clean title line. */
internal fun cleanTitle(text: String): String =
    text.lineSequence().map { it.trim().trim('"', '“', '”', '#', ' ') }
        .firstOrNull { it.isNotEmpty() }
        ?.take(80)
        .orEmpty()

/** Summary text → one QUOTE block per non-blank line (blocks never embed '\n'). */
internal fun summaryLines(text: String): List<String> =
    text.lines().map { it.trim() }.filter { it.isNotEmpty() }

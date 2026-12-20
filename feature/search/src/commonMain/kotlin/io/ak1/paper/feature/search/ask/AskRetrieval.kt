package io.ak1.paper.feature.search.ask

import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.flow.first

/**
 * Honest, embedding-free retrieval for ask-my-notes: keywords from the
 * question drive the existing LIKE search; candidates are ranked by how many
 * keywords they match, then recency. Sub-pages are included — search is
 * already hierarchy-blind.
 */

internal const val MAX_CONTEXT_NOTES = 5
internal const val MAX_NOTE_CHARS = 1500

private val STOPWORDS = setOf(
    "the", "and", "for", "that", "this", "with", "from", "have", "has", "had",
    "was", "were", "are", "you", "your", "about", "what", "when", "where",
    "which", "who", "how", "why", "did", "does", "can", "could", "would",
    "should", "will", "there", "their", "they", "them", "then", "than", "into",
    "note", "notes", "any", "all", "some", "tell", "show", "find", "list",
)

internal fun extractKeywords(question: String): List<String> =
    question.lowercase()
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length >= 3 && it !in STOPWORDS }
        .distinct()
        .take(8)

/**
 * Rank [candidates] for [question]: keyword hits first, newest first among
 * ties. With no usable keywords, recency alone decides.
 */
internal fun rankNotes(
    candidates: List<NoteWithDoodleAndImage>,
    question: String,
): List<NoteWithDoodleAndImage> {
    val keywords = extractKeywords(question)
    return candidates
        .distinctBy { it.note.noteId }
        .map { note ->
            val haystack = note.note.description.lowercase()
            note to keywords.count { it in haystack }
        }
        .sortedWith(compareByDescending<Pair<NoteWithDoodleAndImage, Int>> { it.second }
            .thenByDescending { it.first.note.updatedOn })
        .take(MAX_CONTEXT_NOTES)
        .map { it.first }
}

/** Keyword-driven candidate fetch; falls back to the full root list. */
internal suspend fun retrieveNotes(
    repository: NotesRepository,
    question: String,
): List<NoteWithDoodleAndImage> {
    val keywords = extractKeywords(question)
    val candidates = buildList {
        keywords.forEach { keyword ->
            addAll(repository.getNotesBySearch(keyword).first())
        }
        if (isEmpty()) addAll(repository.observeNotes().first())
    }
    return rankNotes(candidates, question).filter { it.note.description.isNotBlank() }
}

/** A note's display title: its first non-blank line, markers stripped. */
internal fun noteTitle(description: String): String =
    description.lineSequence()
        .map { it.trim().trimStart('#', '>', '-', '*', ' ').removePrefix("[x]").removePrefix("[ ]").trim() }
        .firstOrNull { it.isNotEmpty() }
        ?.take(60)
        ?: "Untitled"

/** The numbered-notes system prompt; the model cites [n] inline. */
internal fun buildAskSystemPrompt(notes: List<NoteWithDoodleAndImage>): String = buildString {
    append(
        "You answer questions using only the user's notes below. " +
            "Cite the notes you draw from inline as [1], [2] and so on. " +
            "If the notes don't contain the answer, say so plainly. Be concise.\n\nNOTES:\n",
    )
    notes.forEachIndexed { index, note ->
        append("[").append(index + 1).append("] ").append(noteTitle(note.note.description)).append('\n')
        append(note.note.description.take(MAX_NOTE_CHARS)).append("\n---\n")
    }
    if (notes.isEmpty()) append("(no notes matched)\n")
}

/** `[n]` citations in [answer] → the notes they refer to, in citation order. */
internal fun citedNotes(
    answer: String,
    context: List<NoteWithDoodleAndImage>,
): List<NoteWithDoodleAndImage> =
    Regex("\\[(\\d{1,2})]").findAll(answer)
        .mapNotNull { it.groupValues[1].toIntOrNull() }
        .mapNotNull { n -> context.getOrNull(n - 1) }
        .distinctBy { it.note.noteId }
        .toList()

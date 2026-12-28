package io.ak1.paper.feature.search.ask

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ak1.paper.domain.ai.AiMessage
import io.ak1.paper.domain.ai.AiQuotaExceededException
import io.ak1.paper.domain.ai.AiService
import io.ak1.paper.domain.ai.AiTier
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A note an answer drew from; tapping opens it. */
data class AskSource(val noteId: String, val title: String)

/** One chat turn; assistant turns may carry [sources] and an [error] flag. */
data class AskTurn(
    val role: String,
    val content: String,
    val sources: List<AskSource> = emptyList(),
    val error: Boolean = false,
)

/**
 * Ask-my-notes: each question re-retrieves context (keywords + recency over
 * the existing search), the conversation itself rides as messages, and the
 * SMART tier answers with inline [n] citations mapped back to notes.
 */
class AskViewModel(
    private val notesRepository: NotesRepository,
    private val aiService: AiService,
) : ViewModel() {

    private val _turns = MutableStateFlow<List<AskTurn>>(emptyList())
    val turns: StateFlow<List<AskTurn>> = _turns.asStateFlow()

    private val _thinking = MutableStateFlow(false)
    val thinking: StateFlow<Boolean> = _thinking.asStateFlow()

    fun ask(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _thinking.value) return
        _turns.update { it + AskTurn("user", trimmed) }
        _thinking.value = true
        viewModelScope.launch {
            runCatching {
                val context = retrieveNotes(notesRepository, trimmed)
                val system = buildAskSystemPrompt(context)
                val history = _turns.value.map { AiMessage(it.role, it.content) }
                val answer = aiService.complete(AiTier.SMART, system, history, maxTokens = 800)
                val sources = citedNotes(answer, context).map {
                    AskSource(it.note.noteId, noteTitle(it.note.description))
                }
                _turns.update { it + AskTurn("assistant", answer.trim(), sources) }
            }.onFailure { e ->
                val message = if (e is AiQuotaExceededException) {
                    "Daily AI allowance used up — add your own key in Settings."
                } else {
                    "That didn't work — try again."
                }
                _turns.update { it + AskTurn("assistant", message, error = true) }
            }
            _thinking.value = false
        }
    }
}

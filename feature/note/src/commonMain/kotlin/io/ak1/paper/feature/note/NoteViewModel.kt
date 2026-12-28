@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.feature.note

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val AUTOSAVE_DEBOUNCE_MS = 1_000L

data class NoteUiState(
    val note: NoteWithDoodleAndImage,
    val loading: Boolean = false,
)

fun emptyNote(id: String): NoteWithDoodleAndImage = NoteWithDoodleAndImage(
    note = Note(
        noteId = id,
        folderId = DEFAULT_FOLDER_ID,
        description = "",
    ),
)

sealed interface NoteEvent {
    data class SaveNote(val note: Note) : NoteEvent

    /** User-initiated delete — undoable via the home screen snackbar. */
    data class DeleteNote(val note: NoteWithDoodleAndImage) : NoteEvent

    /** Silent cleanup of an empty note on exit — not undoable, no snackbar. */
    data class DiscardNote(val note: Note) : NoteEvent
}

class NoteViewModel(
    val noteId: String,
    private val notesRepository: NotesRepository,
    private val undoableDeletion: UndoableNoteDeletion,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoteUiState(note = emptyNote(noteId), loading = true))
    val uiState: StateFlow<NoteUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            notesRepository.getNoteByFlow(noteId).collect { note ->
                _uiState.update { it.copy(note = note ?: emptyNote(noteId), loading = false) }
            }
        }
    }

    fun onEvent(event: NoteEvent) {
        when (event) {
            is NoteEvent.SaveNote -> viewModelScope.launch {
                notesRepository.create(
                    event.note.copy(updatedOn = Clock.System.now().toEpochMilliseconds()),
                )
            }
            is NoteEvent.DeleteNote -> viewModelScope.launch {
                undoableDeletion.delete(event.note)
            }
            is NoteEvent.DiscardNote -> viewModelScope.launch {
                notesRepository.delete(event.note.noteId)
            }
        }
    }
}

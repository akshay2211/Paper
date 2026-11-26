@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.note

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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

const val AUTOSAVE_DEBOUNCE_MS = 1_000L

data class NoteEditorUiState(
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

sealed interface NoteEditorEvent {
    data class SaveNote(val note: Note) : NoteEditorEvent

    /** User-initiated delete — undoable via the home screen snackbar. */
    data class DeleteNote(val note: NoteWithDoodleAndImage) : NoteEditorEvent

    /** Silent cleanup of an empty note on exit — not undoable, no snackbar. */
    data class DiscardNote(val note: Note) : NoteEditorEvent
}

/**
 * Multiplatform twin of feature:note's NoteViewModel for the shared text-only
 * editor. Lives here (not in feature:note) because that module is still
 * Android-bound by its doodle/camera dependencies.
 */
class NoteEditorViewModel(
    val noteId: String,
    private val notesRepository: NotesRepository,
    private val undoableDeletion: UndoableNoteDeletion,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoteEditorUiState(note = emptyNote(noteId), loading = true))
    val uiState: StateFlow<NoteEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            notesRepository.getNoteByFlow(noteId).collect { note ->
                _uiState.update { it.copy(note = note ?: emptyNote(noteId), loading = false) }
            }
        }
    }

    fun onEvent(event: NoteEditorEvent) {
        when (event) {
            is NoteEditorEvent.SaveNote -> viewModelScope.launch {
                notesRepository.create(
                    event.note.copy(updatedOn = Clock.System.now().toEpochMilliseconds()),
                )
            }
            is NoteEditorEvent.DeleteNote -> viewModelScope.launch {
                undoableDeletion.delete(event.note)
            }
            is NoteEditorEvent.DiscardNote -> viewModelScope.launch {
                notesRepository.delete(event.note.noteId)
            }
        }
    }
}

package io.ak1.paper.feature.note

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    data class DeleteNote(val note: Note) : NoteEvent
}

class NoteViewModel(
    val noteId: String,
    private val notesRepository: NotesRepository,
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
                notesRepository.create(event.note.copy(updatedOn = System.currentTimeMillis()))
            }
            is NoteEvent.DeleteNote -> viewModelScope.launch {
                notesRepository.delete(event.note.noteId)
            }
        }
    }
}

package io.ak1.paper.feature.note

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ak1.paper.domain.model.ClickableUri
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.LocalRepository
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val AUTOSAVE_DEBOUNCE_MS = 1_000L

data class NoteUiState(
    val note: NoteWithDoodleAndImage = emptyNote(),
    val loading: Boolean = false,
)

fun emptyNote(id: String? = null): NoteWithDoodleAndImage = NoteWithDoodleAndImage(
    note = Note(
        noteId = id ?: java.util.UUID.randomUUID().toString(),
        folderId = DEFAULT_FOLDER_ID,
        description = "",
    ),
)

sealed interface NoteEvent {
    data class SetSelectedImage(val pos: Int) : NoteEvent
    data class SaveNote(val note: Note) : NoteEvent
    data class DeleteNote(val note: Note) : NoteEvent
    data class SetCurrentMediaList(val uriList: List<ClickableUri>) : NoteEvent
}

class NoteViewModel(
    private val notesRepository: NotesRepository,
    private val localRepository: LocalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoteUiState(loading = true))
    val uiState: StateFlow<NoteUiState> = _uiState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val noteStream = localRepository.currentNote
        .flatMapLatest { id -> notesRepository.getNoteByFlow(id) }

    init {
        viewModelScope.launch {
            noteStream.collect { note ->
                val newNote = note ?: emptyNote(localRepository.currentNote.value)
                _uiState.update { it.copy(note = newNote, loading = false) }
            }
        }
    }

    fun onEvent(event: NoteEvent) {
        when (event) {
            is NoteEvent.SetSelectedImage -> viewModelScope.launch {
                localRepository.saveSelectedPosition(event.pos)
            }
            is NoteEvent.SaveNote -> viewModelScope.launch {
                notesRepository.create(event.note.copy(updatedOn = System.currentTimeMillis()))
            }
            is NoteEvent.DeleteNote -> viewModelScope.launch {
                notesRepository.delete(event.note.noteId)
                localRepository.saveCurrentNote()
            }
            is NoteEvent.SetCurrentMediaList -> viewModelScope.launch {
                localRepository.saveCurrentMediaList(event.uriList)
            }
        }
    }
}

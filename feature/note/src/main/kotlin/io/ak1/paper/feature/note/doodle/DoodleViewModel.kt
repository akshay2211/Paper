package io.ak1.paper.feature.note.doodle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Doodle
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.domain.repository.LocalRepository
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DoodleUiState(
    val doodle: Doodle = Doodle(attachedNoteId = "", rawText = "", base64Text = ""),
    val loading: Boolean = false,
)

sealed interface DoodleEvent {
    data class Save(val doodle: Doodle) : DoodleEvent
    data class Delete(val doodle: Doodle) : DoodleEvent
}

class DoodleViewModel(
    private val notesRepository: NotesRepository,
    private val doodlesRepository: DoodlesRepository,
    private val localRepository: LocalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DoodleUiState(loading = true))
    val uiState: StateFlow<DoodleUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            localRepository.currentDoodleId.collect { doodleId ->
                val doodle = doodlesRepository.getDoodleById(doodleId)
                    ?: Doodle(attachedNoteId = localRepository.currentNote.value, rawText = "", base64Text = "")
                _uiState.update { it.copy(doodle = doodle, loading = false) }
            }
        }
    }

    fun onEvent(event: DoodleEvent) {
        when (event) {
            is DoodleEvent.Save -> viewModelScope.launch {
                val note = notesRepository.getNote(event.doodle.attachedNoteId)
                if (note == null) {
                    notesRepository.create(
                        Note(
                            noteId = event.doodle.attachedNoteId,
                            folderId = DEFAULT_FOLDER_ID,
                            description = "",
                        ),
                    )
                }
                doodlesRepository.create(event.doodle)
            }
            is DoodleEvent.Delete -> viewModelScope.launch {
                doodlesRepository.deleteDoodleById(event.doodle.doodleId)
            }
        }
    }
}

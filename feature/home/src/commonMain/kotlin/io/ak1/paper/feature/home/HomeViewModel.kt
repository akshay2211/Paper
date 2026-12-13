package io.ak1.paper.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import io.ak1.paper.domain.sync.SyncBackend
import io.ak1.paper.domain.sync.SyncStatusSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val notes: List<NoteWithDoodleAndImage> = emptyList(),
    val loading: Boolean = true,
    /**
     * Notes with unsynced local state, or null when sync isn't active
     * (signed out / no backend) — null hides sync chrome entirely, so the
     * open-source build and signed-out users see no indicator at all.
     */
    val pendingSyncNoteIds: Set<String>? = null,
) {
    val isEmpty get() = !loading && notes.isEmpty()
}

sealed interface HomeEvent {
    data class DeleteNote(val note: NoteWithDoodleAndImage) : HomeEvent
    data object UndoDelete : HomeEvent
    data object DismissUndo : HomeEvent
}

class HomeViewModel(
    private val notesRepository: NotesRepository,
    private val undoableDeletion: UndoableNoteDeletion,
    private val syncBackend: SyncBackend,
    private val syncStatus: SyncStatusSource,
) : ViewModel() {

    val pendingDeletion = undoableDeletion.pending

    private val _uiState = MutableStateFlow(HomeUiState(loading = true))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            notesRepository.observeNotes().collect { notes ->
                _uiState.update { it.copy(notes = notes, loading = false) }
            }
        }
        viewModelScope.launch {
            combine(syncBackend.account, syncStatus.pendingNoteIds) { account, pending ->
                if (account == null) null else pending
            }.collect { pending ->
                _uiState.update { it.copy(pendingSyncNoteIds = pending) }
            }
        }
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            is HomeEvent.DeleteNote -> viewModelScope.launch { undoableDeletion.delete(event.note) }
            HomeEvent.UndoDelete -> viewModelScope.launch { undoableDeletion.undo() }
            HomeEvent.DismissUndo -> undoableDeletion.clear()
        }
    }
}

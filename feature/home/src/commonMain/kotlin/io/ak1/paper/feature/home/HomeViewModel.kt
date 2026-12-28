@file:OptIn(ExperimentalCoroutinesApi::class, ExperimentalTime::class)

package io.ak1.paper.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Folder
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.FoldersRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import io.ak1.paper.domain.sync.SyncBackend
import io.ak1.paper.domain.sync.SyncStatusSource
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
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
    /** User folders (the implicit default "Notes" folder is not listed). */
    val folders: List<Folder> = emptyList(),
    val selectedFolderId: String = DEFAULT_FOLDER_ID,
) {
    val isEmpty get() = !loading && notes.isEmpty()
    val isDefaultFolder get() = selectedFolderId == DEFAULT_FOLDER_ID
    val selectedFolder: Folder? get() = folders.firstOrNull { it.id == selectedFolderId }
}

sealed interface HomeEvent {
    data class DeleteNote(val note: NoteWithDoodleAndImage) : HomeEvent
    data object UndoDelete : HomeEvent
    data object DismissUndo : HomeEvent
    data class SelectFolder(val folderId: String) : HomeEvent
    data class CreateFolder(val name: String) : HomeEvent
    data class RenameFolder(val folderId: String, val name: String) : HomeEvent
    data class DeleteFolder(val folderId: String) : HomeEvent
}

class HomeViewModel(
    private val notesRepository: NotesRepository,
    private val foldersRepository: FoldersRepository,
    private val undoableDeletion: UndoableNoteDeletion,
    private val syncBackend: SyncBackend,
    private val syncStatus: SyncStatusSource,
) : ViewModel() {

    val pendingDeletion = undoableDeletion.pending

    private val _uiState = MutableStateFlow(HomeUiState(loading = true))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val selectedFolderId = MutableStateFlow(DEFAULT_FOLDER_ID)

    init {
        viewModelScope.launch {
            selectedFolderId
                .flatMapLatest { folderId -> notesRepository.observeNotes(folderId) }
                .collect { notes ->
                    _uiState.update { it.copy(notes = notes, loading = false) }
                }
        }
        viewModelScope.launch {
            foldersRepository.observeFolders().collect { folders ->
                // A folder deleted elsewhere while selected falls back to default.
                if (selectedFolderId.value != DEFAULT_FOLDER_ID &&
                    folders.none { it.id == selectedFolderId.value }
                ) {
                    selectedFolderId.value = DEFAULT_FOLDER_ID
                }
                _uiState.update { it.copy(folders = folders, selectedFolderId = selectedFolderId.value) }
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
            is HomeEvent.SelectFolder -> {
                selectedFolderId.value = event.folderId
                _uiState.update { it.copy(selectedFolderId = event.folderId, loading = true) }
            }
            is HomeEvent.CreateFolder -> viewModelScope.launch {
                val name = event.name.trim()
                if (name.isNotEmpty()) {
                    val folder = Folder(name = name)
                    foldersRepository.save(folder)
                    onEvent(HomeEvent.SelectFolder(folder.id))
                }
            }
            is HomeEvent.RenameFolder -> viewModelScope.launch {
                val name = event.name.trim()
                val existing = _uiState.value.folders.firstOrNull { it.id == event.folderId }
                if (name.isNotEmpty() && existing != null) {
                    foldersRepository.save(
                        existing.copy(name = name, updatedOn = Clock.System.now().toEpochMilliseconds()),
                    )
                }
            }
            is HomeEvent.DeleteFolder -> viewModelScope.launch {
                foldersRepository.delete(event.folderId)
                if (selectedFolderId.value == event.folderId) {
                    onEvent(HomeEvent.SelectFolder(DEFAULT_FOLDER_ID))
                }
            }
        }
    }
}

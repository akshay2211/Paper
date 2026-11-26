package io.ak1.paper.feature.note.preview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ak1.paper.domain.model.ClickableUri
import io.ak1.paper.domain.model.getUriList
import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.domain.repository.ImageRepository
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PreviewUiState(
    val list: List<ClickableUri> = emptyList(),
    val loading: Boolean = false,
    val selection: Int = 0,
)

sealed interface PreviewEvent {
    data class DeleteMedia(val isDoodle: Boolean, val mediaId: String) : PreviewEvent
}

class PreviewViewModel(
    noteId: String,
    initialIndex: Int,
    private val imageRepository: ImageRepository,
    private val doodlesRepository: DoodlesRepository,
    notesRepository: NotesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PreviewUiState(loading = true, selection = initialIndex))
    val uiState: StateFlow<PreviewUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            notesRepository.getNoteByFlow(noteId).collect { note ->
                note ?: return@collect
                _uiState.update {
                    it.copy(
                        list = note.getUriList(),
                        loading = false,
                    )
                }
            }
        }
    }

    fun onEvent(event: PreviewEvent) {
        when (event) {
            is PreviewEvent.DeleteMedia -> viewModelScope.launch {
                if (event.isDoodle) doodlesRepository.deleteDoodleById(event.mediaId)
                else imageRepository.deleteImageById(event.mediaId)
            }
        }
    }
}

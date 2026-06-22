package io.ak1.paper.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.LocalRepository
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SearchEvent {
    data class SetQuery(val query: String) : SearchEvent
    data class OpenNote(val noteId: String) : SearchEvent
}

class SearchViewModel(
    private val notesRepository: NotesRepository,
    private val localRepository: LocalRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<List<NoteWithDoodleAndImage>> = query
        .flatMapLatest { notesRepository.getNotesBySearch(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onEvent(event: SearchEvent) {
        when (event) {
            is SearchEvent.SetQuery -> query.value = event.query
            is SearchEvent.OpenNote -> viewModelScope.launch {
                localRepository.saveCurrentNote(event.noteId)
            }
        }
    }
}

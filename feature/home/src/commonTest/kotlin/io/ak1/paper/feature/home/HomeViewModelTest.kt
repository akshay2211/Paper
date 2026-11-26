package io.ak1.paper.feature.home

import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val notesRepository = FakeNotesRepository()
    private val localRepository = FakeLocalRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun note(text: String) = NoteWithDoodleAndImage(
        note = Note(folderId = DEFAULT_FOLDER_ID, description = text),
    )

    @Test
    fun uiStateReflectsRepositoryNotes() = runTest {
        notesRepository.notes.value = listOf(note("first"), note("second"))

        val viewModel = HomeViewModel(localRepository, notesRepository)

        assertEquals(listOf("first", "second"), viewModel.uiState.value.notes.map { it.note.description })
        assertFalse(viewModel.uiState.value.loading)
        assertFalse(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun emptyRepositoryYieldsEmptyState() = runTest {
        val viewModel = HomeViewModel(localRepository, notesRepository)

        assertTrue(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun repositoryUpdatesPropagateLive() = runTest {
        val viewModel = HomeViewModel(localRepository, notesRepository)

        notesRepository.notes.value = listOf(note("late arrival"))

        assertEquals(1, viewModel.uiState.value.notes.size)
        assertFalse(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun openNewNoteSelectsAFreshId() = runTest {
        val viewModel = HomeViewModel(localRepository, notesRepository)
        val before = localRepository.currentNote.value

        viewModel.onEvent(HomeEvent.OpenNewNote)

        assertNotEquals(before, localRepository.currentNote.value)
        assertTrue(localRepository.currentNote.value.isNotBlank())
    }

    @Test
    fun openExistingNoteSelectsThatId() = runTest {
        val viewModel = HomeViewModel(localRepository, notesRepository)

        viewModel.onEvent(HomeEvent.OpenExistingNote("note-42"))

        assertEquals("note-42", localRepository.currentNote.value)
    }
}

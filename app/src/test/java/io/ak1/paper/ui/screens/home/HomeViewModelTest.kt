package io.ak1.paper.ui.screens.home

import io.ak1.paper.models.Note
import io.ak1.paper.models.NoteWithDoodleAndImage
import io.ak1.paper.testing.FakeLocalRepository
import io.ak1.paper.testing.FakeNotesRepository
import io.ak1.paper.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private fun noteWith(id: String, body: String) =
        NoteWithDoodleAndImage(Note(DEFAULT, body).apply { noteId = id }, emptyList(), emptyList())

    @Test
    fun `uiState reflects notes emitted by repository`() = runTest {
        val notesRepo = FakeNotesRepository().apply {
            seed(noteWith("a", "first"), noteWith("b", "second"))
        }
        val vm = HomeViewModel(FakeLocalRepository(), notesRepo)

        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(2, state.notes.size)
        assertFalse(state.loading)
        assertFalse(state.isEmpty)
    }

    @Test
    fun `uiState reports empty when repository has no notes`() = runTest {
        val vm = HomeViewModel(FakeLocalRepository(), FakeNotesRepository())

        advanceUntilIdle()

        assertTrue(vm.uiState.value.isEmpty)
    }

    @Test
    fun `OpenExistingNote saves the given id as currentNote`() = runTest {
        val localRepo = FakeLocalRepository()
        val vm = HomeViewModel(localRepo, FakeNotesRepository())

        vm.onEvent(HomeEvent.OpenExistingNote("note-42"))
        advanceUntilIdle()

        assertEquals("note-42", localRepo.currentNote.value)
    }

    @Test
    fun `OpenNewNote rolls a fresh currentNote id`() = runTest {
        val localRepo = FakeLocalRepository()
        val initial = localRepo.currentNote.value
        val vm = HomeViewModel(localRepo, FakeNotesRepository())

        vm.onEvent(HomeEvent.OpenNewNote)
        advanceUntilIdle()

        // saveCurrentNote() with no argument generates a fresh UUID, so the
        // current note must change from whatever it was before.
        assertNotEquals(initial, localRepo.currentNote.value)
        assertTrue(localRepo.currentNote.value.isNotEmpty())
    }

    @Test
    fun `getAllNotesByDescription filters case-insensitively`() = runTest {
        val notesRepo = FakeNotesRepository().apply {
            seed(noteWith("a", "Groceries"), noteWith("b", "Workout plan"))
        }
        val vm = HomeViewModel(FakeLocalRepository(), notesRepo)

        val hits = vm.getAllNotesByDescription("work").first()
        assertEquals(1, hits.size)
        assertEquals("b", hits.first().note.noteId)
    }
}

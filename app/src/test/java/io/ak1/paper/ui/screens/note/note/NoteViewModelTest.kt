package io.ak1.paper.ui.screens.note.note

import io.ak1.paper.models.ClickableUri
import io.ak1.paper.models.Note
import io.ak1.paper.models.NoteWithDoodleAndImage
import io.ak1.paper.testing.FakeLocalRepository
import io.ak1.paper.testing.FakeNotesRepository
import io.ak1.paper.testing.MainDispatcherRule
import io.ak1.paper.ui.screens.home.DEFAULT
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoteViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    @Test
    fun `SaveNote on a fresh note inserts it into the repository`() = runTest {
        val notesRepo = FakeNotesRepository()
        val localRepo = FakeLocalRepository().apply { saveCurrentNote("fresh-1") }
        val vm = NoteViewModel(notesRepo, localRepo)
        advanceUntilIdle()

        val note = Note(DEFAULT, "hello world").apply { noteId = "fresh-1" }
        vm.onEvent(NoteEvent.SaveNote(note))
        advanceUntilIdle()

        val stored = notesRepo.getNote("fresh-1")
        assertNotNull(stored)
        assertEquals("hello world", stored!!.note.description)
    }

    @Test
    fun `SaveNote bumps updatedOn`() = runTest {
        val notesRepo = FakeNotesRepository()
        val vm = NoteViewModel(notesRepo, FakeLocalRepository())
        advanceUntilIdle()

        val originalUpdated = 1L
        val note = Note(DEFAULT, "x").apply {
            noteId = "u1"
            updatedOn = originalUpdated
        }
        vm.onEvent(NoteEvent.SaveNote(note))
        advanceUntilIdle()

        assertNotEquals(originalUpdated, notesRepo.getNote("u1")!!.note.updatedOn)
    }

    @Test
    fun `DeleteNote removes the note and resets currentNote`() = runTest {
        val existing = NoteWithDoodleAndImage(
            Note(DEFAULT, "doomed").apply { noteId = "kill-me" },
            emptyList(), emptyList(),
        )
        val notesRepo = FakeNotesRepository().apply { seed(existing) }
        val localRepo = FakeLocalRepository().apply { saveCurrentNote("kill-me") }
        val vm = NoteViewModel(notesRepo, localRepo)
        advanceUntilIdle()

        vm.onEvent(NoteEvent.DeleteNote(existing.note))
        advanceUntilIdle()

        assertNull(notesRepo.getNote("kill-me"))
        assertNotEquals("kill-me", localRepo.currentNote.value)
    }

    @Test
    fun `uiState loads the note pointed at by LocalRepository_currentNote on init`() = runTest {
        val a = NoteWithDoodleAndImage(
            Note(DEFAULT, "A").apply { noteId = "a" }, emptyList(), emptyList(),
        )
        val notesRepo = FakeNotesRepository().apply { seed(a) }
        val localRepo = FakeLocalRepository().apply { saveCurrentNote("a") }
        val vm = NoteViewModel(notesRepo, localRepo)
        advanceUntilIdle()

        assertEquals("A", vm.uiState.value.note.note.description)
    }

    /**
     * NoteViewModel.init nests two .collect() calls — the inner one never returns,
     * so the outer collector can't observe later currentNote emissions. This means
     * switching the active note while a VM instance is alive doesn't update uiState.
     * Re-enable once that init is refactored (e.g. flatMapLatest).
     */
    @Ignore("Known bug: nested collect() in NoteViewModel.init swallows currentNote changes")
    @Test
    fun `uiState reacts to currentNote changes while VM is alive`() = runTest {
        val a = NoteWithDoodleAndImage(
            Note(DEFAULT, "A").apply { noteId = "a" }, emptyList(), emptyList(),
        )
        val b = NoteWithDoodleAndImage(
            Note(DEFAULT, "B").apply { noteId = "b" }, emptyList(), emptyList(),
        )
        val notesRepo = FakeNotesRepository().apply { seed(a, b) }
        val localRepo = FakeLocalRepository().apply { saveCurrentNote("a") }
        val vm = NoteViewModel(notesRepo, localRepo)
        advanceUntilIdle()
        assertEquals("A", vm.uiState.value.note.note.description)

        localRepo.saveCurrentNote("b")
        advanceUntilIdle()
        assertEquals("B", vm.uiState.value.note.note.description)
    }

    @Test
    fun `SetSelectedImage and SetCurrentMediaList route through LocalRepository`() = runTest {
        val localRepo = FakeLocalRepository()
        val vm = NoteViewModel(FakeNotesRepository(), localRepo)
        advanceUntilIdle()

        vm.onEvent(NoteEvent.SetSelectedImage(3))
        vm.onEvent(NoteEvent.SetCurrentMediaList(mutableListOf(ClickableUri("m1", "uri", 0L, false))))
        advanceUntilIdle()

        assertEquals(3, localRepo.currentSelectedPosition.value)
        assertEquals(1, localRepo.currentMediaList.value.size)
        assertTrue(localRepo.currentMediaList.value.first().uri == "uri")
    }
}

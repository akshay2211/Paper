package io.ak1.paper.ui.screens.note.doodle

import io.ak1.paper.models.Doodle
import io.ak1.paper.models.Note
import io.ak1.paper.models.NoteWithDoodleAndImage
import io.ak1.paper.testing.FakeDoodlesRepository
import io.ak1.paper.testing.FakeLocalRepository
import io.ak1.paper.testing.FakeNotesRepository
import io.ak1.paper.testing.MainDispatcherRule
import io.ak1.paper.ui.screens.home.DEFAULT
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DoodleViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private fun doodleFor(noteId: String, id: String = "d-$noteId") =
        Doodle(noteId, "raw", "base64", "uri").apply { doodleid = id }

    /** Doodle attached to a note that already lives in the notes repository. */
    @Test
    fun `saving a doodle on a saved note does not create a duplicate note`() = runTest {
        val savedNote = NoteWithDoodleAndImage(
            Note(DEFAULT, "existing body").apply { noteId = "n1" },
            emptyList(), emptyList(),
        )
        val notesRepo = FakeNotesRepository().apply { seed(savedNote) }
        val doodlesRepo = FakeDoodlesRepository()
        val vm = DoodleViewModel(notesRepo, doodlesRepo, FakeLocalRepository())
        advanceUntilIdle()

        vm.onEvent(DoodleEvent.Save(doodleFor("n1")))
        advanceUntilIdle()

        // The note still exists exactly as before — saveDoodle must NOT clobber it.
        val stored = notesRepo.getNote("n1")
        assertNotNull(stored)
        assertEquals("existing body", stored!!.note.description)
        // And the doodle is now persisted.
        assertEquals(1, doodlesRepo.store.size)
        assertEquals("n1", doodlesRepo.store.values.first().attachedNoteId)
    }

    /** Doodle attached to a note id that does NOT exist yet — VM must materialize the note. */
    @Test
    fun `saving a doodle on an unsaved note id auto-creates the note`() = runTest {
        val notesRepo = FakeNotesRepository()
        val doodlesRepo = FakeDoodlesRepository()
        val vm = DoodleViewModel(notesRepo, doodlesRepo, FakeLocalRepository())
        advanceUntilIdle()

        assertNull(notesRepo.getNote("ghost-note"))

        vm.onEvent(DoodleEvent.Save(doodleFor("ghost-note")))
        advanceUntilIdle()

        val materialized = notesRepo.getNote("ghost-note")
        assertNotNull("note should be created on-demand", materialized)
        assertEquals(DEFAULT, materialized!!.note.folderId)
        // doodle landed too
        assertEquals(1, doodlesRepo.store.size)
    }

    /** Fresh note: VM was just constructed, no currentNote yet — a doodle drawn straight from
     *  the home FAB-doodle path attaches to the empty placeholder noteId. */
    @Test
    fun `saving a doodle on a fresh empty note creates that note then the doodle`() = runTest {
        val notesRepo = FakeNotesRepository()
        val doodlesRepo = FakeDoodlesRepository()
        val localRepo = FakeLocalRepository().apply { saveCurrentNote("brand-new") }
        val vm = DoodleViewModel(notesRepo, doodlesRepo, localRepo)
        advanceUntilIdle()

        // Initial uiState shape: an empty Doodle attached to the fresh note id.
        assertEquals("", vm.uiState.value.doodle.rawText)
        assertEquals("brand-new", vm.uiState.value.doodle.attachedNoteId)

        vm.onEvent(DoodleEvent.Save(doodleFor("brand-new")))
        advanceUntilIdle()

        assertNotNull(notesRepo.getNote("brand-new"))
        assertEquals(1, doodlesRepo.store.size)
    }

    @Test
    fun `loading reflects the currentDoodleId emitted by LocalRepository`() = runTest {
        val existing = doodleFor("noteX", id = "doodle-77").apply { rawText = "lines" }
        val doodlesRepo = FakeDoodlesRepository().apply { store[existing.doodleid] = existing }
        val localRepo = FakeLocalRepository().apply { saveCurrentDoodleId(existing.doodleid) }
        val vm = DoodleViewModel(FakeNotesRepository(), doodlesRepo, localRepo)

        advanceUntilIdle()

        assertEquals(existing.doodleid, vm.uiState.value.doodle.doodleid)
        assertEquals("lines", vm.uiState.value.doodle.rawText)
    }

    @Test
    fun `delete dispatches to the doodles repository`() = runTest {
        val existing = doodleFor("noteY", id = "doodle-zz")
        val doodlesRepo = FakeDoodlesRepository().apply { store[existing.doodleid] = existing }
        val vm = DoodleViewModel(FakeNotesRepository(), doodlesRepo, FakeLocalRepository())
        advanceUntilIdle()

        vm.onEvent(DoodleEvent.Delete(existing))
        advanceUntilIdle()

        assertTrue(doodlesRepo.store.isEmpty())
    }
}

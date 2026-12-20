package io.ak1.paper.feature.home

import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.sync.SyncAccount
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {


    private val notesRepository = FakeNotesRepository()
    private val foldersRepository = FakeFoldersRepository()
    private val undoableDeletion = FakeUndoableNoteDeletion(notesRepository)
    private val syncBackend = FakeSyncBackend()
    private val syncStatus = FakeSyncStatusSource()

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
    fun syncIndicatorHiddenWhileSignedOutAndGatedOnAccount() = runTest {
        syncStatus.pending.value = setOf("n1")
        val viewModel = HomeViewModel(notesRepository, foldersRepository, undoableDeletion, syncBackend, syncStatus)

        // signed out: no sync chrome even with dirty rows
        assertNull(viewModel.uiState.value.pendingSyncNoteIds)

        syncBackend.accountFlow.value = SyncAccount(id = "u1", email = "u@example.com")
        assertEquals(setOf("n1"), viewModel.uiState.value.pendingSyncNoteIds)

        syncStatus.pending.value = emptySet()
        assertEquals(emptySet(), viewModel.uiState.value.pendingSyncNoteIds)

        syncBackend.accountFlow.value = null
        assertNull(viewModel.uiState.value.pendingSyncNoteIds)
    }

    @Test
    fun uiStateReflectsRepositoryNotes() = runTest {
        notesRepository.notes.value = listOf(note("first"), note("second"))

        val viewModel = HomeViewModel(notesRepository, foldersRepository, undoableDeletion, syncBackend, syncStatus)

        assertEquals(listOf("first", "second"), viewModel.uiState.value.notes.map { it.note.description })
        assertFalse(viewModel.uiState.value.loading)
        assertFalse(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun emptyRepositoryYieldsEmptyState() = runTest {
        val viewModel = HomeViewModel(notesRepository, foldersRepository, undoableDeletion, syncBackend, syncStatus)

        assertTrue(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun repositoryUpdatesPropagateLive() = runTest {
        val viewModel = HomeViewModel(notesRepository, foldersRepository, undoableDeletion, syncBackend, syncStatus)

        notesRepository.notes.value = listOf(note("late arrival"))

        assertEquals(1, viewModel.uiState.value.notes.size)
        assertFalse(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun deleteNoteBecomesPendingAndLeavesTheList() = runTest {
        val target = note("doomed")
        notesRepository.notes.value = listOf(target)
        val viewModel = HomeViewModel(notesRepository, foldersRepository, undoableDeletion, syncBackend, syncStatus)

        viewModel.onEvent(HomeEvent.DeleteNote(target))

        assertNotNull(viewModel.pendingDeletion.value)
        assertEquals(listOf(target.note.noteId), notesRepository.deleted)
    }

    @Test
    fun undoRestoresTheNote() = runTest {
        val target = note("restored")
        notesRepository.notes.value = listOf(target)
        val viewModel = HomeViewModel(notesRepository, foldersRepository, undoableDeletion, syncBackend, syncStatus)
        viewModel.onEvent(HomeEvent.DeleteNote(target))

        viewModel.onEvent(HomeEvent.UndoDelete)

        assertNull(viewModel.pendingDeletion.value)
        assertEquals(1, notesRepository.created.size)
        assertEquals("restored", notesRepository.created[0].description)
    }

    @Test
    fun dismissDropsThePendingNote() = runTest {
        val target = note("gone for good")
        notesRepository.notes.value = listOf(target)
        val viewModel = HomeViewModel(notesRepository, foldersRepository, undoableDeletion, syncBackend, syncStatus)
        viewModel.onEvent(HomeEvent.DeleteNote(target))

        viewModel.onEvent(HomeEvent.DismissUndo)

        assertNull(viewModel.pendingDeletion.value)
        assertTrue(notesRepository.created.isEmpty())
    }
}

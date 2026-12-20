package io.ak1.paper.feature.note

import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class FakeNotesRepository : NotesRepository {
    val notes = MutableStateFlow<List<NoteWithDoodleAndImage>>(emptyList())
    val created = mutableListOf<Note>()
    val deleted = mutableListOf<String>()

    override suspend fun create(note: Note) {
        created += note
    }

    override suspend fun getNote(noteId: String): NoteWithDoodleAndImage? =
        notes.value.find { it.note.noteId == noteId }

    override suspend fun delete(noteId: String) {
        deleted += noteId
    }

    override fun observeNotes(folderId: String): Flow<List<NoteWithDoodleAndImage>> = notes

    override fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>> =
        notes.map { list -> list.filter { it.note.description.contains(query) } }

    override fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?> =
        notes.map { list -> list.find { it.note.noteId == noteId } }

    override suspend fun childNoteIds(parentNoteId: String): List<String> =
        notes.value.filter { it.note.parentNoteId == parentNoteId }.map { it.note.noteId }

    override suspend fun reparentChildrenToRoot(parentNoteId: String) {}

    override suspend fun deleteSubtree(noteId: String) {
        deleted += noteId
    }
}

private class FakeUndoableNoteDeletion : UndoableNoteDeletion {
    private val _pending = MutableStateFlow<NoteWithDoodleAndImage?>(null)
    override val pending: StateFlow<NoteWithDoodleAndImage?> = _pending.asStateFlow()
    val deleted = mutableListOf<String>()

    override suspend fun delete(note: NoteWithDoodleAndImage) {
        _pending.value = note
        deleted += note.note.noteId
    }

    override suspend fun undo() {
        _pending.value = null
    }

    override fun clear() {
        _pending.value = null
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NoteViewModelTest {

    private val notesRepository = FakeNotesRepository()
    private val undoableDeletion = FakeUndoableNoteDeletion()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun persisted(text: String): NoteWithDoodleAndImage {
        val wrapped = NoteWithDoodleAndImage(note = Note(folderId = DEFAULT_FOLDER_ID, description = text))
        notesRepository.notes.value = notesRepository.notes.value + wrapped
        return wrapped
    }

    @Test
    fun loadsTheNoteForItsId() = runTest {
        val existing = persisted("hello world")

        val viewModel = NoteViewModel(existing.note.noteId, notesRepository, undoableDeletion)

        assertEquals("hello world", viewModel.uiState.value.note.note.description)
    }

    @Test
    fun fallsBackToEmptyNoteForUnknownId() = runTest {
        val viewModel = NoteViewModel("missing-id", notesRepository, undoableDeletion)

        val state = viewModel.uiState.value.note
        assertEquals("missing-id", state.note.noteId)
        assertEquals("", state.note.description)
    }

    @Test
    fun externalUpdatesToTheNotePropagate() = runTest {
        val existing = persisted("before")
        val viewModel = NoteViewModel(existing.note.noteId, notesRepository, undoableDeletion)

        notesRepository.notes.value = listOf(
            NoteWithDoodleAndImage(note = existing.note.copy(description = "after")),
        )

        assertEquals("after", viewModel.uiState.value.note.note.description)
    }

    @Test
    fun saveNotePersistsWithFreshTimestamp() = runTest {
        val viewModel = NoteViewModel("some-id", notesRepository, undoableDeletion)
        val note = Note(folderId = DEFAULT_FOLDER_ID, description = "draft", updatedOn = 1L)

        viewModel.onEvent(NoteEvent.SaveNote(note))

        assertEquals(1, notesRepository.created.size)
        assertEquals("draft", notesRepository.created[0].description)
        assertTrue(notesRepository.created[0].updatedOn > 1L)
    }

    @Test
    fun deleteNoteGoesThroughTheUndoableService() = runTest {
        val existing = persisted("to delete")
        val viewModel = NoteViewModel(existing.note.noteId, notesRepository, undoableDeletion)

        viewModel.onEvent(NoteEvent.DeleteNote(existing))

        assertEquals(listOf(existing.note.noteId), undoableDeletion.deleted)
        assertTrue(notesRepository.deleted.isEmpty())
    }

    @Test
    fun discardDeletesSilently() = runTest {
        val existing = persisted("empty leftover")
        val viewModel = NoteViewModel(existing.note.noteId, notesRepository, undoableDeletion)

        viewModel.onEvent(NoteEvent.DiscardNote(existing.note))

        assertEquals(listOf(existing.note.noteId), notesRepository.deleted)
        assertTrue(undoableDeletion.deleted.isEmpty())
    }
}

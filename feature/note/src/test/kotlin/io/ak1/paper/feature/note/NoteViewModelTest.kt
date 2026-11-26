package io.ak1.paper.feature.note

import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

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

    override fun observeNotes(): Flow<List<NoteWithDoodleAndImage>> = notes

    override fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>> =
        notes.map { list -> list.filter { it.note.description.contains(query) } }

    override fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?> =
        notes.map { list -> list.find { it.note.noteId == noteId } }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NoteViewModelTest {

    private val notesRepository = FakeNotesRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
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

        val viewModel = NoteViewModel(existing.note.noteId, notesRepository)

        assertEquals("hello world", viewModel.uiState.value.note.note.description)
    }

    @Test
    fun fallsBackToEmptyNoteForUnknownId() = runTest {
        val viewModel = NoteViewModel("missing-id", notesRepository)

        val state = viewModel.uiState.value.note
        assertEquals("missing-id", state.note.noteId)
        assertEquals("", state.note.description)
    }

    @Test
    fun externalUpdatesToTheNotePropagate() = runTest {
        val existing = persisted("before")
        val viewModel = NoteViewModel(existing.note.noteId, notesRepository)

        notesRepository.notes.value = listOf(
            NoteWithDoodleAndImage(note = existing.note.copy(description = "after")),
        )

        assertEquals("after", viewModel.uiState.value.note.note.description)
    }

    @Test
    fun saveNotePersistsWithFreshTimestamp() = runTest {
        val viewModel = NoteViewModel("some-id", notesRepository)
        val note = Note(folderId = DEFAULT_FOLDER_ID, description = "draft", updatedOn = 1L)

        viewModel.onEvent(NoteEvent.SaveNote(note))

        assertEquals(1, notesRepository.created.size)
        assertEquals("draft", notesRepository.created[0].description)
        assertTrue(notesRepository.created[0].updatedOn > 1L)
    }

    @Test
    fun deleteNoteRemovesIt() = runTest {
        val existing = persisted("to delete")
        val viewModel = NoteViewModel(existing.note.noteId, notesRepository)

        viewModel.onEvent(NoteEvent.DeleteNote(existing.note))

        assertEquals(listOf(existing.note.noteId), notesRepository.deleted)
    }
}

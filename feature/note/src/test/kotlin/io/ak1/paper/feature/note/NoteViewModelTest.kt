package io.ak1.paper.feature.note

import io.ak1.paper.domain.model.ClickableUri
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.ImageChooserType
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.LocalRepository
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
import org.junit.Assert.assertNotEquals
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

private class FakeLocalRepository : LocalRepository {
    override val currentNote = MutableStateFlow("")
    override suspend fun saveCurrentNote(currentNote: String) {
        this.currentNote.value = currentNote
    }

    override val currentDoodleId = MutableStateFlow("")
    override suspend fun saveCurrentDoodleId(currentDoodleId: String) {
        this.currentDoodleId.value = currentDoodleId
    }

    override val currentImageId = MutableStateFlow("")
    override suspend fun saveCurrentImageId(currentImageId: String) {
        this.currentImageId.value = currentImageId
    }

    override val currentImageType = MutableStateFlow(ImageChooserType.NONE)
    override suspend fun saveCurrentImageType(imageChooserType: ImageChooserType) {
        currentImageType.value = imageChooserType
    }

    override val currentMediaList = MutableStateFlow(emptyList<ClickableUri>())
    override suspend fun saveCurrentMediaList(list: List<ClickableUri>) {
        currentMediaList.value = list
    }

    override val currentSelectedPosition = MutableStateFlow(0)
    override suspend fun saveSelectedPosition(position: Int) {
        currentSelectedPosition.value = position
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NoteViewModelTest {

    private val notesRepository = FakeNotesRepository()
    private val localRepository = FakeLocalRepository()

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
    fun loadsTheSelectedNote() = runTest {
        val existing = persisted("hello world")
        localRepository.currentNote.value = existing.note.noteId

        val viewModel = NoteViewModel(notesRepository, localRepository)

        assertEquals("hello world", viewModel.uiState.value.note.note.description)
    }

    @Test
    fun fallsBackToEmptyNoteForUnknownId() = runTest {
        localRepository.currentNote.value = "missing-id"

        val viewModel = NoteViewModel(notesRepository, localRepository)

        val state = viewModel.uiState.value.note
        assertEquals("missing-id", state.note.noteId)
        assertEquals("", state.note.description)
    }

    @Test
    fun switchingSelectionSwitchesTheLoadedNote() = runTest {
        val first = persisted("first")
        val second = persisted("second")
        localRepository.currentNote.value = first.note.noteId
        val viewModel = NoteViewModel(notesRepository, localRepository)

        localRepository.currentNote.value = second.note.noteId

        assertEquals("second", viewModel.uiState.value.note.note.description)
    }

    @Test
    fun saveNotePersistsWithFreshTimestamp() = runTest {
        val viewModel = NoteViewModel(notesRepository, localRepository)
        val note = Note(folderId = DEFAULT_FOLDER_ID, description = "draft", updatedOn = 1L)

        viewModel.onEvent(NoteEvent.SaveNote(note))

        assertEquals(1, notesRepository.created.size)
        assertEquals("draft", notesRepository.created[0].description)
        assertTrue(notesRepository.created[0].updatedOn > 1L)
    }

    @Test
    fun deleteNoteRemovesItAndResetsSelection() = runTest {
        val existing = persisted("to delete")
        localRepository.currentNote.value = existing.note.noteId
        val viewModel = NoteViewModel(notesRepository, localRepository)

        viewModel.onEvent(NoteEvent.DeleteNote(existing.note))

        assertEquals(listOf(existing.note.noteId), notesRepository.deleted)
        assertNotEquals(existing.note.noteId, localRepository.currentNote.value)
    }

    @Test
    fun mediaSelectionEventsReachLocalRepository() = runTest {
        val viewModel = NoteViewModel(notesRepository, localRepository)
        val media = listOf(ClickableUri(id = "d1", uri = "u", updatedOn = 1L, isDoodle = true))

        viewModel.onEvent(NoteEvent.SetSelectedImage(2))
        viewModel.onEvent(NoteEvent.SetCurrentMediaList(media))

        assertEquals(2, localRepository.currentSelectedPosition.value)
        assertEquals(media, localRepository.currentMediaList.value)
    }
}

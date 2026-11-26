package io.ak1.paper.feature.search

import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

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

    private fun seed(vararg texts: String) {
        notesRepository.notes.value = texts.map { note(it) }
    }

    /** results is WhileSubscribed — activate collection on the (unconfined) main dispatcher. */
    private fun kotlinx.coroutines.CoroutineScope.subscribe(viewModel: SearchViewModel): Job =
        launch(Dispatchers.Main) { viewModel.results.collect {} }

    @Test
    fun blankQueryMatchesEverything() = runTest {
        seed("apple pie", "banana bread")
        val viewModel = SearchViewModel(notesRepository, localRepository)
        val job = subscribe(viewModel)

        assertEquals(2, viewModel.results.value.size)
        job.cancel()
    }

    @Test
    fun queryFiltersResults() = runTest {
        seed("apple pie", "banana bread", "apple strudel")
        val viewModel = SearchViewModel(notesRepository, localRepository)
        val job = subscribe(viewModel)

        viewModel.onEvent(SearchEvent.SetQuery("apple"))
        advanceTimeBy(QUERY_DEBOUNCE_MS + 50)

        assertEquals(
            listOf("apple pie", "apple strudel"),
            viewModel.results.value.map { it.note.description },
        )
        job.cancel()
    }

    @Test
    fun clearingQueryRestoresAllResults() = runTest {
        seed("apple pie", "banana bread")
        val viewModel = SearchViewModel(notesRepository, localRepository)
        val job = subscribe(viewModel)

        viewModel.onEvent(SearchEvent.SetQuery("banana"))
        advanceTimeBy(QUERY_DEBOUNCE_MS + 50)
        assertEquals(1, viewModel.results.value.size)

        viewModel.onEvent(SearchEvent.SetQuery(""))
        advanceTimeBy(QUERY_DEBOUNCE_MS + 50)
        assertEquals(2, viewModel.results.value.size)
        job.cancel()
    }

    @Test
    fun noMatchYieldsEmptyResults() = runTest {
        seed("apple pie")
        val viewModel = SearchViewModel(notesRepository, localRepository)
        val job = subscribe(viewModel)

        viewModel.onEvent(SearchEvent.SetQuery("zebra"))
        advanceTimeBy(QUERY_DEBOUNCE_MS + 50)

        assertTrue(viewModel.results.value.isEmpty())
        job.cancel()
    }

    @Test
    fun openNoteSelectsItForTheEditor() = runTest {
        val viewModel = SearchViewModel(notesRepository, localRepository)

        viewModel.onEvent(SearchEvent.OpenNote("note-7"))

        assertEquals("note-7", localRepository.currentNote.value)
    }
}

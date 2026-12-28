package io.ak1.paper.feature.search

import io.ak1.paper.domain.ai.AiMessage
import io.ak1.paper.domain.ai.AiQuotaExceededException
import io.ak1.paper.domain.ai.AiService
import io.ak1.paper.domain.ai.AiTier
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.feature.search.ask.AskViewModel
import io.ak1.paper.feature.search.ask.buildAskSystemPrompt
import io.ak1.paper.feature.search.ask.citedNotes
import io.ak1.paper.feature.search.ask.extractKeywords
import io.ak1.paper.feature.search.ask.noteTitle
import io.ak1.paper.feature.search.ask.rankNotes
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

private fun note(id: String, text: String, updatedOn: Long = 100) = NoteWithDoodleAndImage(
    Note(noteId = id, folderId = DEFAULT_FOLDER_ID, description = text, updatedOn = updatedOn),
)

@OptIn(ExperimentalCoroutinesApi::class)
class AskTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ---- retrieval ----

    @Test
    fun keywordsDropStopwordsAndShortWords() {
        // "what/did/for/the" are stopwords, "i" is too short; content words stay.
        assertEquals(
            listOf("pack", "gokarna", "trip"),
            extractKeywords("What did I pack for the Gokarna trip?"),
        )
    }

    @Test
    fun rankingPrefersKeywordHitsThenRecency() {
        val notes = listOf(
            note("old-hit", "gokarna beach plan", updatedOn = 10),
            note("new-miss", "grocery list", updatedOn = 999),
            note("new-hit", "gokarna train tickets", updatedOn = 500),
        )
        val ranked = rankNotes(notes, "when is the gokarna trip")
        assertEquals(listOf("new-hit", "old-hit", "new-miss"), ranked.map { it.note.noteId })
    }

    @Test
    fun citationsMapBackToContextNotes() {
        val context = listOf(note("a", "# Alpha"), note("b", "# Beta"), note("c", "# Gamma"))
        val cited = citedNotes("Per [2] and [1], and again [2]; [9] is out of range.", context)
        assertEquals(listOf("b", "a"), cited.map { it.note.noteId })
    }

    @Test
    fun systemPromptNumbersAndTitlesNotes() {
        val prompt = buildAskSystemPrompt(listOf(note("a", "# Trip plan\ndetails here")))
        assertTrue("[1] Trip plan" in prompt)
        assertTrue("details here" in prompt)
        assertEquals("Untitled", noteTitle("   \n "))
    }

    // ---- view model ----

    private class ScriptedAi(var answer: String = "ok", var fail: Throwable? = null) : AiService {
        var lastSystem: String? = null
        var lastMessages: List<AiMessage> = emptyList()
        override val available: Flow<Boolean> = flowOf(true)
        override suspend fun complete(
            tier: AiTier,
            system: String,
            messages: List<AiMessage>,
            maxTokens: Int,
        ): String {
            lastSystem = system
            lastMessages = messages
            fail?.let { throw it }
            return answer
        }
    }

    @Test
    fun askRetrievesContextAndAttachesCitedSources() = runTest {
        val repo = FakeNotesRepository()
        repo.notes.value = listOf(
            note("t1", "# Gokarna trip\ntrain at 6pm"),
            note("g1", "# Groceries\nmilk"),
        )
        val ai = ScriptedAi(answer = "The train leaves at 6pm [1].")
        val vm = AskViewModel(repo, ai)

        vm.ask("when does the gokarna train leave")

        val turns = vm.turns.value
        assertEquals(2, turns.size)
        assertEquals("user", turns[0].role)
        val assistant = turns[1]
        assertTrue("6pm" in assistant.content)
        assertEquals(listOf("t1"), assistant.sources.map { it.noteId })
        assertEquals("Gokarna trip", assistant.sources.single().title)
        assertTrue("train at 6pm" in (ai.lastSystem ?: ""))
        assertEquals("when does the gokarna train leave", ai.lastMessages.last().content)
    }

    @Test
    fun quotaFailureBecomesFriendlyErrorTurn() = runTest {
        val repo = FakeNotesRepository()
        val ai = ScriptedAi(fail = AiQuotaExceededException("spent"))
        val vm = AskViewModel(repo, ai)

        vm.ask("anything at all")

        val assistant = vm.turns.value.last()
        assertTrue(assistant.error)
        assertTrue("Settings" in assistant.content)
    }
}

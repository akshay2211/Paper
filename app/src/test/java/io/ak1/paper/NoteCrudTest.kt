package io.ak1.paper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.feature.note.AUTOSAVE_DEBOUNCE_MS
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.context.GlobalContext

class NoteCrudTest : PaperUiTest() {

    private fun typeInEditor(text: String) {
        composeRule.onNode(hasSetTextAction(), useUnmergedTree = true).performTextInput(text)
    }

    @Test
    fun createNoteFromFab() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")
        waitForEditorField()

        typeInEditor("Hello from the test")
        composeRule.onNodeWithContentDescription("Save note").performClick()

        waitForText("Hello from the test")
        composeRule.onNodeWithText("just now", substring = true).assertIsDisplayed()
    }

    @Test
    fun autosavePersistsWhileStillTyping() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")
        waitForEditorField()

        typeInEditor("autosaved content")
        // LaunchedEffect delays run on the compose test rule's virtual clock
        composeRule.mainClock.advanceTimeBy(AUTOSAVE_DEBOUNCE_MS + 500)

        // persisted while the editor is still open — no explicit save
        val repository = GlobalContext.get().get<NotesRepository>()
        val deadline = System.currentTimeMillis() + 5_000
        var saved = false
        while (!saved && System.currentTimeMillis() < deadline) {
            composeRule.waitForIdle()
            saved = runBlocking { repository.observeNotes().first() }
                .any { it.note.description.contains("autosaved content") }
        }
        assertTrue("autosave never persisted the note", saved)
    }

    @Test
    fun emptyNoteIsDiscardedOnSave() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")

        composeRule.onNodeWithContentDescription("Save note").performClick()

        // back on home, still in the empty state (3 layered placeholder images)
        waitForText("Paper")
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("image").fetchSemanticsNodes().size == 3
        }
    }

    @Test
    fun editExistingNote() {
        seedNote("original content")
        waitForText("original content")

        composeRule.onNodeWithText("original content", substring = true).performClick()
        waitForContentDescription("Save note")
        waitForEditorField()
        typeInEditor("EDITED ")
        composeRule.onNodeWithContentDescription("Save note").performClick()

        waitForText("EDITED")
        composeRule.onNodeWithText("original content", substring = true).assertIsDisplayed()
    }

    @Test
    fun deleteNoteAfterConfirmation() {
        seedNote("note to delete")
        waitForText("note to delete")

        composeRule.onNodeWithText("note to delete", substring = true).performClick()
        waitForContentDescription("Delete note")
        composeRule.onNodeWithContentDescription("Delete note").performClick()

        waitForText("Remove saved note")
        composeRule.onNodeWithText("OK").performClick()

        waitForTextGone("note to delete")
        // undo-able snackbar on home instead of a terminal toast
        waitForText("Note deleted")
        composeRule.onNodeWithText("Undo").assertIsDisplayed()
    }

    @Test
    fun undoRestoresDeletedNote() {
        seedNote("nearly lost")
        waitForText("nearly lost")

        composeRule.onNodeWithText("nearly lost", substring = true).performClick()
        waitForContentDescription("Delete note")
        composeRule.onNodeWithContentDescription("Delete note").performClick()
        waitForText("Remove saved note")
        composeRule.onNodeWithText("OK").performClick()
        waitForText("Note deleted")

        composeRule.onNodeWithText("Undo").performClick()

        waitForText("nearly lost")
    }

    @Test
    fun swipeToDeleteShowsUndoSnackbar() {
        seedNote("swiped away")
        waitForText("swiped away")

        composeRule.onNodeWithText("swiped away", substring = true).performTouchInput { swipeLeft() }

        waitForText("Note deleted")
        waitForTextGone("swiped away")
    }

    @Test
    fun cancellingDeleteKeepsNote() {
        seedNote("precious note")
        waitForText("precious note")

        composeRule.onNodeWithText("precious note", substring = true).performClick()
        waitForContentDescription("Delete note")
        composeRule.onNodeWithContentDescription("Delete note").performClick()

        waitForText("Remove saved note")
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("precious note")
    }
}

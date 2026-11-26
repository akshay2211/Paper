package io.ak1.paper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.shadows.ShadowToast

class NoteCrudTest : PaperUiTest() {

    private fun typeInEditor(text: String) {
        composeRule.onNode(hasSetTextAction()).performTextInput(text)
    }

    @Test
    fun createNoteFromFab() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")

        typeInEditor("Hello from the test")
        composeRule.onNodeWithContentDescription("Save note").performClick()

        waitForText("Hello from the test")
        composeRule.onNodeWithText("just now", substring = true).assertIsDisplayed()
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
        assertEquals("Note Deleted", ShadowToast.getTextOfLatestToast())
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

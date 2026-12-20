package io.ak1.paper

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Test

/** Nested pages: creating a sub-page, navigating in, and the roots-only home. */
class NestedPagesUiTest : PaperUiTest() {

    private fun typeInEditor(text: String) {
        composeRule.onNode(hasSetTextAction(), useUnmergedTree = true).performTextInput(text)
    }

    @Test
    fun createPageNavigatesInAndTitleShowsOnParentNotHome() {
        // A new root note.
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")
        waitForEditorField()
        typeInEditor("Parent note")

        // Add a nested page via the options sheet.
        composeRule.onNodeWithContentDescription("Note options").performClick()
        waitForText("New page")
        composeRule.onNodeWithText("New page").performClick()

        // Landed inside the freshly created child; give it a title.
        waitForEditorField()
        typeInEditor("Child page title")
        composeRule.onNodeWithContentDescription("Back").performClick()

        // Back on the parent, the page row reflects the child's title.
        waitForText("Child page title")

        // Back to home: the parent is a root note; the sub-page is not a card.
        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Parent note")
        waitForTextGone("Child page title")
    }
}

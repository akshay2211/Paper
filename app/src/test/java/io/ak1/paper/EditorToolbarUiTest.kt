package io.ak1.paper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Test

/**
 * The expandable floating toolbar in the block editor: the collapsed pill keeps
 * the primary actions reachable, and the toggle reveals/hides the formatting
 * rail. Expansion is asserted via the toggle's content description, which flips
 * between "Formatting" and "Hide formatting" with the same `expanded` state that
 * shows the rail. The rail's contents are pinned visually by the Roborazzi
 * golden `note_editor_toolbar_expanded`, and each formatting operation by
 * ToolbarActionsTest.
 */
class EditorToolbarUiTest : PaperUiTest() {

    private fun openEditor() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")
        waitForEditorField()
    }

    @Test
    fun collapsedPillKeepsPrimaryActionsButHidesFormatting() {
        openEditor()

        // Always-visible primary action + the expand toggle.
        composeRule.onNodeWithContentDescription("Note options").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Formatting").assertIsDisplayed()

        // Formatting chips are collapsed away until expanded.
        composeRule.onNodeWithText("H1").assertDoesNotExist()
    }

    @Test
    fun toggleExpandsAndCollapsesTheFormattingRail() {
        openEditor()

        composeRule.onNodeWithContentDescription("Formatting").performClick()
        waitForContentDescription("Hide formatting")
        composeRule.onNodeWithContentDescription("Hide formatting").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Hide formatting").performClick()
        waitForContentDescription("Formatting")
        composeRule.onNodeWithContentDescription("Formatting").assertIsDisplayed()
    }
}

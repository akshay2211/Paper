package io.ak1.paper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import org.junit.Test

class OptionsAndDoodleTest : PaperUiTest() {

    private fun openOptionsSheet() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Note options")
        composeRule.onNodeWithContentDescription("Note options").performClick()
        waitForText("Add Doodle")
    }

    @Test
    fun optionsSheetListsMediaEntries() {
        openOptionsSheet()
        composeRule.onNodeWithText("Add Image").assertIsDisplayed()
        composeRule.onNodeWithText("Add Doodle").assertIsDisplayed()
        // Robolectric reports no camera hardware, so Take Photo must be absent.
        composeRule.onNodeWithText("Take Photo").assertDoesNotExist()
    }

    @Test
    fun addDoodleOpensDoodleScreen() {
        openOptionsSheet()
        composeRule.onNodeWithText("Add Doodle").performClick()

        waitForText("Doodle")
        composeRule.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Redo").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Save doodle").assertIsDisplayed()
    }

    @Test
    fun drawingAStrokeEnablesUndo() {
        openOptionsSheet()
        composeRule.onNodeWithText("Add Doodle").performClick()
        waitForText("Doodle")

        // the dismissed bottom sheet still contributes a root, so pick the window root
        composeRule.onAllNodes(isRoot()).onFirst().performTouchInput {
            swipe(start = center, end = center + androidx.compose.ui.geometry.Offset(150f, 150f))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Undo").assertIsDisplayed()
    }

    @Test
    fun trashOnBlankDoodleReturnsToEditor() {
        openOptionsSheet()
        composeRule.onNodeWithText("Add Doodle").performClick()
        waitForText("Doodle")

        composeRule.onNodeWithContentDescription("Delete doodle").performClick()

        waitForContentDescription("Save note")
    }
}

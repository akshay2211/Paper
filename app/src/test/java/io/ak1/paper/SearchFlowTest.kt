package io.ak1.paper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Test

class SearchFlowTest : PaperUiTest() {

    private fun openSearch() {
        composeRule.onNodeWithContentDescription("Search").performClick()
        waitForContentDescription("Back")
    }

    @Test
    fun queryFiltersNotes() {
        seedNote("apple pie recipe")
        seedNote("banana bread recipe")
        waitForText("apple pie recipe")

        openSearch()
        composeRule.onNode(hasSetTextAction(), useUnmergedTree = true).performTextInput("apple")
        advanceClock(400)

        waitForText("apple pie recipe")
        waitForTextGone("banana bread recipe")
    }

    @Test
    fun clearButtonResetsQuery() {
        seedNote("apple pie recipe")
        seedNote("banana bread recipe")
        waitForText("apple pie recipe")

        openSearch()
        composeRule.onNode(hasSetTextAction(), useUnmergedTree = true).performTextInput("banana")
        advanceClock(400)
        waitForTextGone("apple pie recipe")

        composeRule.onNodeWithContentDescription("Clear query").performClick()
        waitForText("apple pie recipe")
        composeRule.onNodeWithText("banana bread recipe", substring = true).assertIsDisplayed()
    }

    @Test
    fun tappingResultOpensThatNote() {
        seedNote("meeting notes for monday")
        waitForText("meeting notes")

        openSearch()
        composeRule.onNode(hasSetTextAction(), useUnmergedTree = true).performTextInput("monday")
        advanceClock(400)
        waitForText("meeting notes")

        composeRule.onNodeWithText("meeting notes", substring = true).performClick()
        waitForContentDescription("Save note")
        waitForText("meeting notes for monday")
    }

    @Test
    fun backReturnsHome() {
        openSearch()
        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Paper")
        composeRule.onNodeWithContentDescription("New note").assertIsDisplayed()
    }
}

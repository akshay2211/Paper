package io.ak1.paper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Test

class NavigationFlowTest : PaperUiTest() {

    @Test
    fun homeShowsTitleActionsAndFab() {
        composeRule.onNodeWithText("Paper").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Search").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Settings").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("New note").assertIsDisplayed()
    }

    @Test
    fun homeToSearchAndBack() {
        composeRule.onNodeWithContentDescription("Search").performClick()
        waitForContentDescription("Back")

        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Paper")
        composeRule.onNodeWithContentDescription("New note").assertIsDisplayed()
    }

    @Test
    fun homeToSettingsAndBack() {
        composeRule.onNodeWithContentDescription("Settings").performClick()
        waitForText("Theme")
        composeRule.onNodeWithText("Settings").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Paper")
    }

    @Test
    fun fabOpensEditorAndBackReturnsHome() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")
        composeRule.onNodeWithContentDescription("Delete note").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Note options").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Paper")
    }
}

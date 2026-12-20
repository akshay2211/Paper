package io.ak1.paper

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Test

/** The slash (/) command menu inside the block editor. */
class SlashMenuUiTest : PaperUiTest() {

    private fun typeInEditor(text: String) {
        composeRule.onNode(hasSetTextAction(), useUnmergedTree = true).performTextInput(text)
    }

    @Test
    fun slashOpensMenuAndPickingConvertsTheBlock() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")
        waitForEditorField()

        typeInEditor("/")
        waitForText("Heading 1")

        composeRule.onNodeWithText("Heading 1").performClick()
        waitForTextGone("Numbered list") // menu dismissed

        typeInEditor("Big title")
        composeRule.onNodeWithContentDescription("Save note").performClick()

        // persisted as a heading: the derived description carries the # prefix
        waitForText("# Big title")
    }

    @Test
    fun queryFiltersAndSpaceDismisses() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")
        waitForEditorField()

        typeInEditor("/div")
        waitForText("Divider")
        waitForTextGone("Heading 1") // filtered out

        typeInEditor(" ")
        waitForTextGone("Divider") // whitespace breaks the trigger
    }
}

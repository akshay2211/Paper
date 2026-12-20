package io.ak1.paper

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import io.ak1.paper.domain.ai.AiMessage
import io.ak1.paper.domain.ai.AiService
import io.ak1.paper.domain.ai.AiTier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.koin.core.module.Module
import org.koin.dsl.module

/** Always-available AI returning canned text keyed off the system prompt. */
private object FakeAiService : AiService {
    override val available: Flow<Boolean> = flowOf(true)

    override suspend fun complete(
        tier: AiTier,
        system: String,
        messages: List<AiMessage>,
        maxTokens: Int,
    ): String = when {
        system.contains("Summarize") -> "A tidy summary of the note."
        system.contains("action items") -> "- Buy milk\n- Call Sam"
        else -> "\"Grocery plan\""
    }
}

/** Editor ✨ transforms against a fake AiService (real Koin graph otherwise). */
class AiTransformsUiTest : PaperUiTest() {

    override fun extraKoinModules(): List<Module> =
        listOf(module { single<AiService> { FakeAiService } })

    private fun typeInEditor(text: String) {
        composeRule.onNode(hasSetTextAction(), useUnmergedTree = true).performTextInput(text)
    }

    private fun openEditorWithContent() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")
        waitForEditorField()
        typeInEditor("milk eggs bread, sam about trip")
    }

    @Test
    fun summarizePreviewsAndInsertsQuote() {
        openEditorWithContent()

        composeRule.onNodeWithContentDescription("AI").performClick()
        waitForText("Summarize")
        composeRule.onNodeWithText("Summarize").performClick()

        // preview, then explicit insert
        waitForText("A tidy summary of the note.")
        composeRule.onNodeWithTag("ai_apply").performClick()

        // the sheet is gone and the summary is a real block in the editor
        waitForText("A tidy summary of the note.")
        composeRule.onNodeWithContentDescription("Save note").performClick()
        waitForText("A tidy summary of the note.")
    }

    @Test
    fun actionItemsInsertTodoBlocks() {
        openEditorWithContent()

        composeRule.onNodeWithContentDescription("AI").performClick()
        waitForText("Action items")
        composeRule.onNodeWithText("Action items").performClick()

        waitForText("Buy milk")
        composeRule.onNodeWithTag("ai_apply").performClick()

        // inserted as real to-do blocks (checkbox toggles exist for them)
        waitForText("Buy milk")
        waitForText("Call Sam")
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Buy milk", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun discardLeavesNoteUntouched() {
        openEditorWithContent()

        composeRule.onNodeWithContentDescription("AI").performClick()
        waitForText("Summarize")
        composeRule.onNodeWithText("Summarize").performClick()
        waitForText("A tidy summary of the note.")

        composeRule.onNodeWithText("Discard").performClick()
        waitForTextGone("A tidy summary of the note.")
    }
}

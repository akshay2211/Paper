package io.ak1.paper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Emulator (instrumented) smoke test of the editor's expandable floating
 * toolbar — the same expand/collapse flow as [EditorToolbarUiTest] but on a
 * real device/emulator against the production Koin graph.
 *
 * Run with a running emulator/device attached:
 *   ./gradlew :app:connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class EditorToolbarInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun waitForContentDescription(description: String) {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun newNoteExpandsAndCollapsesTheFloatingToolbar() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")

        // Collapsed: the primary action stays reachable, the rail is hidden.
        composeRule.onNodeWithContentDescription("Note options").assertIsDisplayed()

        // Expand → the toggle flips its label (same state that shows the rail).
        composeRule.onNodeWithContentDescription("Formatting").performClick()
        waitForContentDescription("Hide formatting")
        composeRule.onNodeWithContentDescription("Hide formatting").assertIsDisplayed()

        // Collapse again.
        composeRule.onNodeWithContentDescription("Hide formatting").performClick()
        waitForContentDescription("Formatting")
        composeRule.onNodeWithContentDescription("Formatting").assertIsDisplayed()
    }
}

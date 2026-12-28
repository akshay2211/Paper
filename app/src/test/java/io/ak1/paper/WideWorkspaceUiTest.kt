package io.ak1.paper

import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.koin.core.context.GlobalContext
import org.robolectric.annotation.Config

/**
 * On a wide window (tablet / unfolded foldable, forced here with a ≥840dp
 * qualifier) the note editor gains a left page-tree sidebar for the current
 * document; a compact window keeps the single-pane editor (covered elsewhere).
 */
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
class WideWorkspaceUiTest : PaperUiTest() {

    private fun seedChildPage(parentId: String, text: String): String {
        val repository = GlobalContext.get().get<NotesRepository>()
        val note = Note(folderId = DEFAULT_FOLDER_ID, description = text, parentNoteId = parentId)
        runBlocking { repository.create(note) }
        return note.noteId
    }

    private fun openDocumentWithAChild() {
        val rootId = seedNote("Parent document")
        seedChildPage(rootId, "Child page one")
        waitForText("Parent document")
        composeRule.onNodeWithText("Parent document", substring = true).performClick()
        waitForContentDescription("Save note")
    }

    /** The sidebar rows are clickable (merged) nodes; match them unmerged. */
    private fun sidebarShows(text: String): Boolean =
        composeRule.onAllNodesWithText(text, substring = true, useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()

    @Test
    fun wideDocumentShowsThePageTreeSidebarWithItsPages() {
        openDocumentWithAChild()

        waitForText("Pages") // sidebar header → the wide branch is active
        composeRule.waitUntil(5_000) { sidebarShows("Child page one") }
    }

    @Test
    fun selectingAPageInTheSidebarShowsItInTheDetailPane() {
        openDocumentWithAChild()
        composeRule.waitUntil(5_000) { sidebarShows("Child page one") }

        composeRule.onNodeWithText("Child page one", substring = true, useUnmergedTree = true).performClick()

        // The detail editor now holds the child's text (editable field).
        waitForText("Child page one")
    }

    @Test
    fun addingASubPageFromTheSidebarCreatesAndOpensIt() {
        openDocumentWithAChild()
        composeRule.waitUntil(5_000) { sidebarShows("Child page one") }

        // The row ＋ adds a sub-page under that row; first row is the document root.
        composeRule.onAllNodesWithContentDescription("Add sub-page", useUnmergedTree = true)
            .onFirst().performClick()

        // The new blank page shows as "Untitled" and is now the selection.
        composeRule.waitUntil(5_000) { sidebarShows("Untitled") }
    }

    @Test
    fun wideWorkspaceGolden() {
        openDocumentWithAChild()
        composeRule.waitUntil(5_000) { sidebarShows("Child page one") }
        composeRule.onAllNodes(isRoot()).onFirst()
            .captureRoboImage(
                "src/test/screenshots/workspace_wide.png",
                // Same cross-OS anti-aliasing tolerance as AppScreenshotTest.
                roborazziOptions = com.github.takahirom.roborazzi.RoborazziOptions(
                    compareOptions = com.github.takahirom.roborazzi.RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
                ),
            )
    }
}

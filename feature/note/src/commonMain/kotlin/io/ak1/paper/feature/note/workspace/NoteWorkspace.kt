package io.ak1.paper.feature.note.workspace

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.ak1.paper.core.designsystem.PaperEditorTheme
import io.ak1.paper.domain.model.ImageChooserType
import io.ak1.paper.feature.note.editor.BlockEditorScreen

/** Width at (and above) which the document gets a page-tree sidebar. */
val WIDE_WORKSPACE_THRESHOLD: Dp = 840.dp

/**
 * Hosts the note editor, adding a left page-tree sidebar on wide windows
 * (tablets, unfolded foldables, desktop). On a compact window it is exactly the
 * single-pane editor as before, and opening a sub-page navigates out via
 * [onOpenPageExternal]. On a wide window the selected page is held in state:
 * the sidebar and in-editor page links both just change the selection, keeping
 * the whole document in one screen.
 *
 * The doodle/image/preview callbacks take the active note id because, in the
 * wide pane, that is the selected sub-page rather than the entry note.
 */
@Composable
fun NoteWorkspace(
    noteId: String,
    folderId: String,
    onOpenDoodle: (noteId: String, doodleId: String?) -> Unit,
    onOpenImage: (noteId: String, chooser: ImageChooserType) -> Unit,
    onOpenPreview: (noteId: String, index: Int) -> Unit,
    onOpenHistory: (noteId: String) -> Unit,
    onOpenPageExternal: (childNoteId: String) -> Unit,
    backPress: () -> Unit,
    wideThreshold: Dp = WIDE_WORKSPACE_THRESHOLD,
) {
    PaperEditorTheme {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < wideThreshold) {
            BlockEditorScreen(
                noteId = noteId,
                folderId = folderId,
                onOpenDoodle = { doodleId -> onOpenDoodle(noteId, doodleId) },
                onOpenImage = { chooser -> onOpenImage(noteId, chooser) },
                onOpenPreview = { index -> onOpenPreview(noteId, index) },
                onOpenPage = onOpenPageExternal,
                onOpenHistory = onOpenHistory,
                backPress = backPress,
            )
        } else {
            // Reset to the document's entry note if the route itself changes.
            var selected by rememberSaveable(noteId) { mutableStateOf(noteId) }
            Row(Modifier.fillMaxSize()) {
                PageTreeSidebar(
                    documentNoteId = noteId,
                    selectedNoteId = selected,
                    onSelect = { selected = it },
                    modifier = Modifier.width(300.dp).fillMaxHeight(),
                )
                VerticalDivider()
                // key() so switching pages rebuilds the editor (fresh focus/
                // scroll state); the editor's own ViewModel is keyed by noteId.
                key(selected) {
                    BlockEditorScreen(
                        noteId = selected,
                        folderId = folderId,
                        onOpenDoodle = { doodleId -> onOpenDoodle(selected, doodleId) },
                        onOpenImage = { chooser -> onOpenImage(selected, chooser) },
                        onOpenPreview = { index -> onOpenPreview(selected, index) },
                        onOpenPage = { child -> selected = child },
                        onOpenHistory = onOpenHistory,
                        backPress = backPress,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    }
}

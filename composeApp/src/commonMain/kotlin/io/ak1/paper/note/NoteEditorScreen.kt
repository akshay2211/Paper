@file:OptIn(FlowPreview::class)

package io.ak1.paper.note

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import io.ak1.paper.core.ui.CustomAlertDialog
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.deletion_confirmation
import io.ak1.paper.core.ui.generated.resources.ic_back
import io.ak1.paper.core.ui.generated.resources.ic_check
import io.ak1.paper.core.ui.generated.resources.ic_trash
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Shared text-only note editor for desktop / iOS / web. Mirrors the Android
 * NoteScreen's load-once + debounced-autosave + discard-empty-on-exit
 * behavior, without the doodle/image attachments.
 */
@Composable
fun NoteEditorScreen(noteId: String, backPress: () -> Unit) {
    val viewModel = koinViewModel<NoteEditorViewModel>(parameters = { parametersOf(noteId) })
    val uiState by viewModel.uiState.collectAsState()
    val descriptionState = rememberRichTextState()
    // The editor is populated exactly once, from the first persisted emission
    // (uiState starts as an empty placeholder with the same noteId, so keying
    // the load on noteId would fire too early and show a blank editor).
    var editorLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.loading) {
        if (!uiState.loading && !editorLoaded) {
            descriptionState.setMarkdown(uiState.note.note.description)
            editorLoaded = true
        }
    }

    // Autosave: persist a debounced snapshot of the editor so a crash never
    // loses more than the last second of typing. Blank bodies are skipped —
    // discarding empty notes stays an exit-time decision. Armed only after
    // the initial content is in the editor.
    LaunchedEffect(editorLoaded) {
        if (!editorLoaded) return@LaunchedEffect
        snapshotFlow { descriptionState.annotatedString.text }
            .debounce(AUTOSAVE_DEBOUNCE_MS)
            .collect { text ->
                val latest = viewModel.uiState.value.note.note
                val body = descriptionState.toMarkdown().trim()
                if (text.isNotBlank() && body != latest.description) {
                    viewModel.onEvent(NoteEditorEvent.SaveNote(latest.copy(description = body)))
                }
            }
    }

    fun saveAndExit() {
        val note = viewModel.uiState.value.note
        val body = descriptionState.toMarkdown().trim()
        if (note.note.description != body) {
            viewModel.onEvent(NoteEditorEvent.SaveNote(note.note.copy(description = body)))
        }
        if (descriptionState.annotatedString.text.isBlank() &&
            note.doodleList.isEmpty() && note.imageList.isEmpty()
        ) {
            viewModel.onEvent(NoteEditorEvent.DiscardNote(note.note))
        }
        backPress()
    }

    val (showDialog, setShowDialog) = remember { mutableStateOf(false) }
    val noteFont = TextStyle(
        fontWeight = FontWeight.Thin,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 20.sp,
        letterSpacing = 0.10.sp,
    )

    Scaffold(
        modifier = Modifier.statusBarsPadding(),
        topBar = {
            Row(modifier = Modifier.fillMaxWidth()) {
                PaperIconButton(icon = Res.drawable.ic_back) { saveAndExit() }
                Spacer(modifier = Modifier.weight(1f))
                PaperIconButton(icon = Res.drawable.ic_trash) { setShowDialog(true) }
                PaperIconButton(icon = Res.drawable.ic_check) { saveAndExit() }
            }
        },
    ) { paddingValues ->
        BasicRichTextEditor(
            state = descriptionState,
            textStyle = noteFont,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .imePadding(),
        )
    }

    CustomAlertDialog(
        title = Res.string.deletion_confirmation,
        showDialog = showDialog,
        setShowDialog = setShowDialog,
    ) {
        // undo snackbar is shown by the home screen, which observes the deletion
        viewModel.onEvent(NoteEditorEvent.DeleteNote(uiState.note))
        backPress()
    }
}

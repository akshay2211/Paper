@file:OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)

package io.ak1.paper.feature.note

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.rememberAsyncImagePainter
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import io.ak1.paper.core.ui.CustomAlertDialog
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.deletion_confirmation
import io.ak1.paper.core.ui.generated.resources.ic_back
import io.ak1.paper.core.ui.generated.resources.ic_check
import io.ak1.paper.core.ui.generated.resources.ic_more
import io.ak1.paper.core.ui.generated.resources.ic_trash
import io.ak1.paper.core.ui.generated.resources.note_removed
import io.ak1.paper.core.ui.timeAgoInSeconds
import io.ak1.paper.domain.model.ImageChooserType
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.model.getUriList
import io.ak1.paper.feature.note.options.NoteOptionsSheet
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun NoteScreen(
    noteId: String,
    onOpenDoodle: (doodleId: String?) -> Unit,
    onOpenImage: (ImageChooserType) -> Unit,
    onOpenPreview: (index: Int) -> Unit,
    backPress: () -> Unit,
) {
    val noteViewModel = koinViewModel<NoteViewModel>(parameters = { parametersOf(noteId) })
    val uiState by noteViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val noteRemovedMessage = stringResource(Res.string.note_removed)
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

    // Autosave: persist a debounced snapshot of the editor so a crash or process
    // death never loses more than the last second of typing. Blank bodies are
    // skipped — discarding empty notes stays an exit-time decision. Armed only
    // after the initial content is in the editor.
    LaunchedEffect(editorLoaded) {
        if (!editorLoaded) return@LaunchedEffect
        snapshotFlow { descriptionState.annotatedString.text }
            .debounce(AUTOSAVE_DEBOUNCE_MS)
            .collect { text ->
                val latest = noteViewModel.uiState.value.note.note
                val body = descriptionState.toMarkdown().trim()
                if (text.isNotBlank() && body != latest.description) {
                    noteViewModel.onEvent(NoteEvent.SaveNote(latest.copy(description = body)))
                }
            }
    }

    fun currentBody() = descriptionState.toMarkdown().trim()
    fun currentBodyIsEmpty() = descriptionState.annotatedString.text.isBlank()

    fun saveAndExit(note: NoteWithDoodleAndImage) {
        val body = currentBody()
        if (note.note.description != body) {
            noteViewModel.onEvent(NoteEvent.SaveNote(note.note.copy(description = body)))
        }
        if (currentBodyIsEmpty() && note.doodleList.isEmpty() && note.imageList.isEmpty()) {
            noteViewModel.onEvent(NoteEvent.DeleteNote(note.note))
        }
    }

    var showOptionsSheet by remember { mutableStateOf(false) }

    NoteScreenContent(
        uiState = uiState,
        descriptionState = descriptionState,
        save = { saveAndExit(uiState.note) },
        delete = {
            noteViewModel.onEvent(NoteEvent.DeleteNote(uiState.note.note))
            Toast.makeText(context, noteRemovedMessage, Toast.LENGTH_LONG).show()
            backPress()
        },
        selection = onOpenPreview,
        backPress = backPress,
        openOptions = { showOptionsSheet = true },
    )

    if (showOptionsSheet) {
        ModalBottomSheet(onDismissRequest = { showOptionsSheet = false }) {
            NoteOptionsSheet(
                onAddDoodle = {
                    showOptionsSheet = false
                    onOpenDoodle(null)
                },
                onAddImage = { chooser ->
                    showOptionsSheet = false
                    onOpenImage(chooser)
                },
            )
        }
    }
}

@Composable
private fun NoteScreenContent(
    uiState: NoteUiState,
    descriptionState: RichTextState,
    save: () -> Unit,
    delete: () -> Unit,
    selection: (index: Int) -> Unit,
    backPress: () -> Unit,
    openOptions: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { mutableStateOf(false) }
    // Focus is re-requested from an effect, never from inside onFocusChanged: that
    // callback runs during the focus invalidation pass, where the editor's node may
    // not be attached yet ("visitAncestors called on an unattached node" crash).
    var refocusRequested by remember { mutableStateOf(false) }
    val (showDialog, setShowDialog) = remember { mutableStateOf(false) }

    LaunchedEffect(refocusRequested) {
        if (refocusRequested) {
            focusRequester.requestFocus()
            refocusRequested = false
        }
    }
    val noteFont = TextStyle(
        fontWeight = FontWeight.Thin,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 20.sp,
        letterSpacing = 0.10.sp,
    )

    BackHandler(enabled = true) {
        save()
        backPress()
    }

    Scaffold(
        modifier = Modifier.statusBarsPadding(),
        topBar = {
            NotesTopBar(
                backPress = { backPress() },
                save = {
                    keyboard?.hide()
                    save()
                    backPress()
                },
                showDialog = { setShowDialog(true) },
            )
        },
        bottomBar = {
            NotesBottomBar(uiState.note.note) {
                keyboard?.hide()
                openOptions()
            }
        },
        content = { paddingValues ->
            Column(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize(),
            ) {
                val data = uiState.note.getUriList()
                if (data.isNotEmpty()) {
                    LazyRow(modifier = Modifier.padding(5.dp, 15.dp)) {
                        itemsIndexed(data) { index, item ->
                            Image(
                                painter = rememberAsyncImagePainter(model = item.uri),
                                contentScale = ContentScale.Crop,
                                contentDescription = null,
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(150.dp)
                                    .padding(5.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .clickable { selection(index) },
                            )
                        }
                    }
                }

                RichEditorToolbar(descriptionState)

                BasicRichTextEditor(
                    state = descriptionState,
                    textStyle = noteFont,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f, true)
                        .padding(14.dp, 3.dp, 14.dp, 50.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { focusState ->
                            if (!focusState.isFocused && uiState.note.note.description.isEmpty()) {
                                refocusRequested = true
                            }
                            if (focus.value != focusState.isFocused) {
                                focus.value = focusState.isFocused
                                if (!focusState.isFocused && !showDialog) {
                                    keyboard?.hide()
                                }
                            }
                        },
                )
            }
        },
    )

    CustomAlertDialog(
        title = Res.string.deletion_confirmation,
        showDialog = showDialog,
        setShowDialog = setShowDialog,
    ) { delete() }
}

@Composable
private fun NotesTopBar(backPress: () -> Unit, save: () -> Unit, showDialog: () -> Unit) {
    TopAppBar(
        title = {},
        navigationIcon = { PaperIconButton(icon = Res.drawable.ic_back, contentDescription = "Back", onClick = backPress) },
        actions = {
            PaperIconButton(icon = Res.drawable.ic_check, contentDescription = "Save note", onClick = save)
            PaperIconButton(icon = Res.drawable.ic_trash, contentDescription = "Delete note", onClick = showDialog)
        },
    )
}

@Composable
private fun NotesBottomBar(note: Note, onClick: () -> Unit) {
    Column(
        Modifier
            .navigationBarsPadding()
            .imePadding(),
    ) {
        BottomAppBar(
            modifier = Modifier.height(46.dp),
            contentPadding = PaddingValues(4.dp, 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Last updated ${note.updatedOn.timeAgoInSeconds()}",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(8.dp, 0.dp),
                )
                Spacer(modifier = Modifier.weight(1f, true))
                PaperIconButton(icon = Res.drawable.ic_more, contentDescription = "Note options", onClick = onClick)
            }
        }
    }
}

private val BoldStyle = SpanStyle(fontWeight = FontWeight.Bold)
private val ItalicStyle = SpanStyle(fontStyle = FontStyle.Italic)
private val UnderlineStyle = SpanStyle(textDecoration = TextDecoration.Underline)
private val StrikeStyle = SpanStyle(textDecoration = TextDecoration.LineThrough)
private val H1Style = SpanStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold)
private val H2Style = SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold)

@Composable
private fun RichEditorToolbar(state: RichTextState) {
    val current = state.currentSpanStyle
    val isBold = current.fontWeight == FontWeight.Bold
    val isItalic = current.fontStyle == FontStyle.Italic
    val isUnderline = current.textDecoration?.contains(TextDecoration.Underline) == true
    val isStrike = current.textDecoration?.contains(TextDecoration.LineThrough) == true
    val isH1 = current.fontSize == H1Style.fontSize
    val isH2 = current.fontSize == H2Style.fontSize

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolbarButton("B", isBold) { state.toggleSpanStyle(BoldStyle) }
        ToolbarButton("I", isItalic, fontStyle = FontStyle.Italic) { state.toggleSpanStyle(ItalicStyle) }
        ToolbarButton("U", isUnderline, decoration = TextDecoration.Underline) { state.toggleSpanStyle(UnderlineStyle) }
        ToolbarButton("S", isStrike, decoration = TextDecoration.LineThrough) { state.toggleSpanStyle(StrikeStyle) }
        ToolbarDivider()
        ToolbarButton("H1", isH1) { state.toggleSpanStyle(H1Style) }
        ToolbarButton("H2", isH2) { state.toggleSpanStyle(H2Style) }
        ToolbarDivider()
        ToolbarButton("•", state.isUnorderedList) { state.toggleUnorderedList() }
        ToolbarButton("1.", state.isOrderedList) { state.toggleOrderedList() }
        ToolbarDivider()
        ToolbarButton("</>", state.isCodeSpan) { state.toggleCodeSpan() }
    }
}

@Composable
private fun ToolbarButton(
    label: String,
    active: Boolean,
    fontStyle: FontStyle = FontStyle.Normal,
    decoration: TextDecoration? = null,
    onClick: () -> Unit,
) {
    val container =
        if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
        else MaterialTheme.colorScheme.surface
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(onClick = onClick)
            .defaultMinSize(minWidth = 36.dp, minHeight = 32.dp)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontStyle = fontStyle,
                textDecoration = decoration,
            ),
        )
    }
}

@Composable
private fun ToolbarDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .height(20.dp)
            .width(1.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    )
}

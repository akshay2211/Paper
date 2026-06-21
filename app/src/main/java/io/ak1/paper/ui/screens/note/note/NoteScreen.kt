@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3Api::class)

package io.ak1.paper.ui.screens.note.note

import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextInputService
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import io.ak1.paper.R
import io.ak1.paper.models.Note
import io.ak1.paper.models.NoteWithDoodleAndImage
import io.ak1.paper.ui.component.CustomAlertDialog
import io.ak1.paper.ui.component.PaperIconButton
import io.ak1.paper.ui.screens.Destinations
import io.ak1.paper.ui.utils.getUriList
import io.ak1.paper.ui.utils.timeAgoInSeconds
import org.koin.compose.viewmodel.koinViewModel

/**
 * Created by akshay on 23/02/22
 * https://ak1.io
 */

@Composable
fun NoteScreen(navigateTo: (String) -> Unit, backPress: () -> Unit) {
    val noteViewModel = koinViewModel<NoteViewModel>()
    val uiState by noteViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val descriptionState = rememberRichTextState()
    var lastLoadedNoteId by remember { mutableStateOf<String?>(null) }

    // Load the note body only when the active note changes — re-keying on `uiState`
    // would clobber unsaved edits every time the VM re-emits.
    LaunchedEffect(uiState.note.note.noteId) {
        if (lastLoadedNoteId != uiState.note.note.noteId) {
            descriptionState.setMarkdown(uiState.note.note.description)
            lastLoadedNoteId = uiState.note.note.noteId
        }
    }

    fun currentBody() = descriptionState.toMarkdown().trim()
    fun currentBodyIsEmpty() = descriptionState.annotatedString.text.isBlank()

    fun saveAndExit(note: NoteWithDoodleAndImage) {
        val body = currentBody()
        if (note.note.description != body) {
            note.note.description = body
            noteViewModel.onEvent(NoteEvent.SaveNote(note.note))
        }
        if (currentBodyIsEmpty() && note.doodleList.isEmpty() && note.imageList.isEmpty()) {
            noteViewModel.onEvent(NoteEvent.DeleteNote(note.note))
        }
    }

    NoteScreen(
        uiState, descriptionState, { saveAndExit(uiState.note) },
        {   //delete
            noteViewModel.onEvent(NoteEvent.DeleteNote(uiState.note.note))
            Toast.makeText(context, R.string.note_removed, Toast.LENGTH_LONG).show()
            backPress.invoke()
        }, { pos ->
            noteViewModel.onEvent(NoteEvent.SetSelectedImage(pos))
            noteViewModel.onEvent(NoteEvent.SetCurrentMediaList(uiState.note.getUriList()))
        }, backPress, navigateTo
    )

}


@Composable
fun NoteScreen(
    uiState: NoteUiState,
    descriptionState: RichTextState,
    save: () -> Unit,
    delete: () -> Unit,
    selection: (id: Int) -> Unit,
    backPress: () -> Unit,
    navigateTo: (String) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val inputService = LocalTextInputService.current
    val focus = remember { mutableStateOf(false) }
    val (showDialog, setShowDialog) = remember { mutableStateOf(false) }
    val noteFont = TextStyle(
        fontWeight = FontWeight.Thin,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 20.sp,
        letterSpacing = 0.10.sp
    )

    BackHandler(enabled = true) {
        save.invoke()
        backPress.invoke()
    }

    Scaffold(
        modifier = Modifier.statusBarsPadding(),
        topBar = {
            NotesTopBar({ backPress.invoke() }, {
                inputService?.hideSoftwareKeyboard()
                save.invoke()
                backPress.invoke()
            }, { setShowDialog(true) })
        },
        bottomBar = {
            NotesBottomBar(uiState.note.note) {
                inputService?.hideSoftwareKeyboard()
                //  focusRequester.freeFocus()
                navigateTo(Destinations.OPTIONS_ROUTE)
            }
        },
        content = { paddingValues ->
            val pv = paddingValues.calculateBottomPadding()
            Column(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize()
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
                                    .clickable {
                                        Log.e("uiState.selection", "NoteScreen=>  $index")
                                        selection(index)
                                        navigateTo(Destinations.PREVIEW_ROUTE)
                                    },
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
                                focusRequester.requestFocus()
                            }
                            if (focus.value != focusState.isFocused) {
                                focus.value = focusState.isFocused
                                if (!focusState.isFocused && !showDialog) {
                                    inputService?.hideSoftwareKeyboard()
                                }
                            }
                        }
                )
            }
        })
    CustomAlertDialog(
        titleId = R.string.deletion_confirmation,
        showDialog = showDialog,
        setShowDialog = setShowDialog
    ) { delete.invoke() }
}

@Composable
fun NotesTopBar(backPress: () -> Unit, save: () -> Unit, showDialog: () -> Unit) {
    TopAppBar(
        title = {},
        navigationIcon = {
            PaperIconButton(id = R.drawable.ic_back) {
                backPress.invoke()
            }
        },
        actions = {
            PaperIconButton(
                id = R.drawable.ic_check,
                /*   tint = if (description.value.text.trim()
                           .isEmpty()
                   ) MaterialTheme.colorScheme.primaryVariant else MaterialTheme.colorScheme.primary*/
            ) {
                save.invoke()
            }
            PaperIconButton(
                id = R.drawable.ic_trash,
                /*tint = if (description.value.text.trim()
                        .isEmpty()
                ) MaterialTheme.colorScheme.primaryVariant else MaterialTheme.colorScheme.primary*/
            ) {
                showDialog.invoke()
                /*if (note != null) {
                    setShowDialog(true)
                }*/
            }
        },
        //backgroundColor = MaterialTheme.colorScheme.background,
        //elevation = 0.dp
    )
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
        ToolbarButton("I", isItalic, fontStyle = FontStyle.Italic) {
            state.toggleSpanStyle(ItalicStyle)
        }
        ToolbarButton("U", isUnderline, decoration = TextDecoration.Underline) {
            state.toggleSpanStyle(UnderlineStyle)
        }
        ToolbarButton("S", isStrike, decoration = TextDecoration.LineThrough) {
            state.toggleSpanStyle(StrikeStyle)
        }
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

@Composable
fun NotesBottomBar(note: Note, onClick: () -> Unit) {
    Column(
        Modifier
            .navigationBarsPadding()
            .imePadding()
    ) {
        BottomAppBar(
            modifier = Modifier.height(46.dp),
            //backgroundColor = MaterialTheme.colorScheme.background,
            contentPadding = PaddingValues(4.dp, 4.dp),
            content = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {

                    note.updatedOn.timeAgoInSeconds().let {
                        Text(
                            text = "Last updated $it",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(8.dp, 0.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f, true))
                    PaperIconButton(id = R.drawable.ic_more, onClick = onClick)
                }
            }
        )
    }
}




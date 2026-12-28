@file:OptIn(ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.note.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import io.ak1.paper.core.designsystem.PaperEditorTheme
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.ic_back
import io.ak1.paper.core.ui.generated.resources.ic_check
import coil3.compose.rememberAsyncImagePainter
import io.ak1.paper.core.ui.CustomAlertDialog
import io.ak1.paper.core.ui.generated.resources.deletion_confirmation
import io.ak1.paper.core.ui.generated.resources.ic_check
import io.ak1.paper.core.ui.generated.resources.ic_image
import io.ak1.paper.core.ui.generated.resources.ic_more
import io.ak1.paper.core.ui.generated.resources.ic_trash
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.ImageChooserType
import io.ak1.paper.feature.note.options.NoteOptionsSheet
import io.ak1.paper.feature.note.platform.PlatformBackHandler
import io.ak1.paper.feature.note.share.CollaboratorPresence
import io.ak1.paper.feature.note.share.ShareAffordance
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Hand-rolled drag-to-reorder for the block list. The dragged item follows the
 * pointer via a translation; whenever its midpoint crosses another item the
 * underlying list is reordered and the translation re-based so the item
 * doesn't visually jump. Layout indices equal block indices because blocks are
 * the LazyColumn's only items.
 */
@Stable
internal class DragDropState(
    private val listState: LazyListState,
    private val onMove: (Int, Int) -> Unit,
) {
    var draggingKey by mutableStateOf<String?>(null)
        private set
    var draggingOffset by mutableStateOf(0f)
        private set
    private var draggingIndex: Int? = null

    fun onDragStart(key: String) {
        draggingKey = key
        draggingIndex = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.index
        draggingOffset = 0f
    }

    fun onDrag(delta: Float) {
        draggingOffset += delta
        val index = draggingIndex ?: return
        val visible = listState.layoutInfo.visibleItemsInfo
        val current = visible.firstOrNull { it.index == index } ?: return
        autoScroll(current)
        val middle = current.offset + draggingOffset + current.size / 2f
        val target = visible.firstOrNull {
            it.index != index && middle >= it.offset && middle <= it.offset + it.size
        } ?: return
        onMove(index, target.index)
        draggingOffset += current.offset - target.offset
        draggingIndex = target.index
    }

    /**
     * Dragging into the viewport's edge zones scrolls the list under the
     * pointer (move-driven: it advances while the pointer moves). The scrolled
     * amount is folded into the translation so the item stays under the finger.
     */
    private fun autoScroll(current: androidx.compose.foundation.lazy.LazyListItemInfo) {
        val info = listState.layoutInfo
        val zone = 160f
        val top = current.offset + draggingOffset
        val bottom = top + current.size
        val overshootDown = bottom - (info.viewportEndOffset - zone)
        val overshootUp = (info.viewportStartOffset + zone) - top
        val scroll = when {
            overshootDown > 0 -> overshootDown.coerceAtMost(48f)
            overshootUp > 0 -> -overshootUp.coerceAtMost(48f)
            else -> return
        }
        draggingOffset += listState.dispatchRawDelta(scroll)
    }

    fun onDragEnd() {
        draggingKey = null
        draggingIndex = null
        draggingOffset = 0f
    }
}

/**
 * DB-backed block editor. The Labs entry edits [BLOCK_LAB_NOTE_ID] (seeded
 * with demo content on first open); every change persists through
 * [BlockEditorViewModel] as per-block rows that the sync engine will carry.
 * Media is created by the existing screens (drawbox / capture) and adopted
 * into blocks by the ViewModel when the note's media lists change.
 */
@Composable
fun BlockEditorScreen(
    noteId: String,
    onOpenDoodle: (doodleId: String?) -> Unit,
    onOpenImage: (ImageChooserType) -> Unit,
    onOpenPreview: (index: Int) -> Unit,
    onOpenPage: (childNoteId: String) -> Unit,
    onOpenHistory: (noteId: String) -> Unit,
    backPress: () -> Unit,
    /** Folder a brand-new note lands in; an existing note keeps its own. */
    folderId: String = DEFAULT_FOLDER_ID,
    modifier: Modifier = Modifier,
) {
    // Keyed by noteId so a two-pane host swapping the shown page gets a fresh
    // editor+ViewModel per note instead of reusing the previous note's state.
    val viewModel = koinViewModel<BlockEditorViewModel>(key = noteId, parameters = { parametersOf(noteId, folderId) })
    val loading by viewModel.loading.collectAsState()
    val media by viewModel.media.collectAsState()
    val editor = viewModel.editor
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val dragState = remember { DragDropState(listState) { from, to -> editor.moveBlock(from, to) } }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    val aiAvailable by viewModel.aiAvailable.collectAsState()
    val aiState by viewModel.aiState.collectAsState()
    // Non-null only for a nested sub-page: names the parent so you can tell
    // you're one level deep (a top-level note shows a blank title).
    val parentTitle by viewModel.parentTitle.collectAsState()
    val (showDeleteDialog, setShowDeleteDialog) = remember { mutableStateOf(false) }
    var showVersionMenu by remember { mutableStateOf(false) }
    var showSaveVersionDialog by remember { mutableStateOf(false) }
    // A page pending deletion, plus its direct sub-page count (drives whether
    // the keep-or-delete choice is offered).
    var pagePendingDelete by remember { mutableStateOf<PageBlock?>(null) }
    var pendingSubPageCount by remember { mutableStateOf(0) }

    fun saveAndExit() {
        viewModel.flush()
        backPress()
    }

    PlatformBackHandler(enabled = true) { saveAndExit() }

    PaperEditorTheme {
    androidx.compose.material3.Scaffold(
        modifier = modifier.statusBarsPadding(),
        topBar = {
            TopAppBar(
                title = {
                    // Breadcrumb for sub-pages only; tap to go back up to the parent.
                    parentTitle?.let { parent ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { saveAndExit() }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("📄", fontSize = 15.sp, modifier = Modifier.padding(end = 6.dp))
                            Text(
                                text = parent,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    PaperIconButton(icon = Res.drawable.ic_back, contentDescription = "Back", onClick = ::saveAndExit)
                },
                actions = {
                    // Both render only when a real share/collab backend is bound
                    // (invisible in the open-source build).
                    CollaboratorPresence(noteId)
                    ShareAffordance(noteId)
                    PaperIconButton(icon = Res.drawable.ic_check, contentDescription = "Save note", onClick = ::saveAndExit)
                    PaperIconButton(icon = Res.drawable.ic_trash, contentDescription = "Delete note") {
                        setShowDeleteDialog(true)
                    }
                    Box {
                        PaperIconButton(icon = Res.drawable.ic_more, contentDescription = "Versions") {
                            showVersionMenu = true
                        }
                        DropdownMenu(expanded = showVersionMenu, onDismissRequest = { showVersionMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Save version") },
                                onClick = {
                                    showVersionMenu = false
                                    showSaveVersionDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Version history") },
                                onClick = {
                                    showVersionMenu = false
                                    // Flush first so history lists the note as it looks now.
                                    viewModel.flush()
                                    onOpenHistory(noteId)
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            // Floating pill, right-aligned above the keyboard/nav bar. Hosted in
            // the bottomBar slot (not an overlay) so Scaffold manages the IME
            // inset — a BottomEnd overlay with imePadding gets pushed off-screen
            // when the editor auto-focuses.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(16.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                EditorFloatingToolbar(
                    editor = editor,
                    onAddMedia = { showOptionsSheet = true },
                    onAi = if (aiAvailable) {
                        { showAiSheet = true }
                    } else {
                        null
                    },
                )
            }
        },
    ) { padding ->
        if (loading) {
            Box(modifier = Modifier.padding(padding).fillMaxSize())
            return@Scaffold
        }

        // Focus can target a block that isn't composed yet (Enter on the last
        // visible row creates the new block below the viewport; LazyColumn
        // never composes off-screen items, so its focus effect would never
        // run and the cursor would stay put). Scroll the target into view
        // first; the row's own effect then consumes the request.
        LaunchedEffect(editor.focusRequest) {
            val request = editor.focusRequest ?: return@LaunchedEffect
            val index = editor.blocks.indexOfFirst { it.id == request.blockId }
            if (index < 0) return@LaunchedEffect
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == index }
            when {
                item == null -> listState.animateScrollToItem(index)
                // partially hidden behind the bottom edge → nudge up
                item.offset + item.size > info.viewportEndOffset ->
                    listState.animateScrollBy(
                        (item.offset + item.size - info.viewportEndOffset).toFloat(),
                    )
            }
        }

        // Re-read child-note titles for any page blocks whenever the editor is
        // (re)composed with content loaded — covers returning from a sub-page
        // whose title the user just changed.
        LaunchedEffect(Unit) { viewModel.refreshPageTitles() }

        val numbers = editor.orderedNumbers()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                // Taps on empty space (below the last block, between blocks)
                // put the cursor at the document tail. pointerInput, not
                // clickable: clickable merges descendant semantics, which
                // would collapse the whole list for tests and TalkBack.
                .pointerInput(Unit) {
                    detectTapGestures { editor.focusTail() }
                },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 14.dp, end = 14.dp, top = 4.dp, bottom = 120.dp,
            ),
        ) {
            items(editor.blocks, key = { it.id }) { block ->
                val isDragging = dragState.draggingKey == block.id
                val itemModifier = Modifier
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (dragState.draggingKey == block.id) dragState.draggingOffset else 0f
                    }
                    .then(if (isDragging) Modifier else Modifier.animateItem())
                when (block) {
                    is TextBlock -> TextBlockRow(
                        editor = editor,
                        block = block,
                        number = numbers[block.id],
                        modifier = itemModifier,
                        onSlashCommand = { command ->
                            editor.consumeSlash(block)
                            when (command.id) {
                                SlashCommandId.TODO -> editor.setKind(block, TextBlockKind.TODO)
                                SlashCommandId.BULLET -> editor.setKind(block, TextBlockKind.BULLET)
                                SlashCommandId.NUMBERED -> editor.setKind(block, TextBlockKind.NUMBERED)
                                SlashCommandId.HEADING1 -> editor.setKind(block, TextBlockKind.HEADING1)
                                SlashCommandId.HEADING2 -> editor.setKind(block, TextBlockKind.HEADING2)
                                SlashCommandId.QUOTE -> editor.setKind(block, TextBlockKind.QUOTE)
                                SlashCommandId.CODE -> editor.setKind(block, TextBlockKind.CODE)
                                SlashCommandId.DIVIDER -> editor.insertAfterFocused(DividerBlock())
                                SlashCommandId.PAGE -> scope.launch {
                                    val childId = viewModel.createPage()
                                    withContext(Dispatchers.Main.immediate) { onOpenPage(childId) }
                                }
                                SlashCommandId.DOODLE -> onOpenDoodle(null)
                                SlashCommandId.IMAGE -> showOptionsSheet = true
                            }
                        },
                    )
                    is ImageBlock -> ImageBlockItem(
                        editor = editor,
                        block = block,
                        ref = block.mediaId?.let { media[it] },
                        dragState = dragState,
                        onOpen = {
                            val index = block.mediaId?.let { viewModel.previewIndexOf(it) } ?: -1
                            if (index >= 0) onOpenPreview(index) else block.expanded = !block.expanded
                        },
                        modifier = itemModifier,
                    )
                    is DoodleBlock -> DoodleBlockItem(
                        editor = editor,
                        block = block,
                        ref = block.mediaId?.let { media[it] },
                        dragState = dragState,
                        onOpen = {
                            block.mediaId?.let(onOpenDoodle) ?: run { block.selected = !block.selected }
                        },
                        modifier = itemModifier,
                    )
                    is DividerBlock -> DividerBlockItem(editor, block, itemModifier)
                    is PageBlock -> PageBlockItem(
                        block = block,
                        onOpen = { block.childNoteId?.let(onOpenPage) },
                        onRequestDelete = {
                            scope.launch {
                                pendingSubPageCount =
                                    block.childNoteId?.let { viewModel.subPageCount(it) } ?: 0
                                pagePendingDelete = block
                            }
                        },
                        modifier = itemModifier,
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { setShowDeleteDialog(false) }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = org.jetbrains.compose.resources.stringResource(Res.string.deletion_confirmation),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { setShowDeleteDialog(false) }) { Text("Cancel") }
                        TextButton(
                            onClick = {
                                setShowDeleteDialog(false)
                                // undo snackbar is shown by the home screen,
                                // which observes the deletion
                                viewModel.deleteNote { backPress() }
                            },
                        ) { Text("OK") }
                    }
                }
            }
        }
    }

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
                onAddPage = {
                    showOptionsSheet = false
                    scope.launch {
                        val childId = viewModel.createPage()
                        // Resume explicitly on Main before navigating: the
                        // suspend hop crosses Room's executor, and NavController
                        // must only ever be touched on the main thread.
                        withContext(Dispatchers.Main.immediate) { onOpenPage(childId) }
                    }
                },
            )
        }
    }

    if (showAiSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showAiSheet = false
                viewModel.dismissAi()
            },
        ) {
            AiSheetContent(
                state = aiState,
                onRun = { viewModel.runAiTransform(it) },
                onApply = {
                    viewModel.applyAiResult()
                    showAiSheet = false
                },
                onDiscard = {
                    viewModel.dismissAi()
                    showAiSheet = false
                },
            )
        }
    }

    if (showSaveVersionDialog) {
        SaveVersionDialog(
            onDismiss = { showSaveVersionDialog = false },
            onSave = { name ->
                viewModel.saveVersion(name)
                showSaveVersionDialog = false
            },
        )
    }

    pagePendingDelete?.let { page ->
        PageDeleteDialog(
            subPageCount = pendingSubPageCount,
            onDismiss = { pagePendingDelete = null },
            onKeep = {
                viewModel.deletePage(page, keepChildren = true)
                pagePendingDelete = null
            },
            onDelete = {
                viewModel.deletePage(page, keepChildren = false)
                pagePendingDelete = null
            },
        )
    }
    }
}

@Composable
private fun PageBlockItem(
    block: PageBlock,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.06f))
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "📄", fontSize = 18.sp, modifier = Modifier.padding(end = 10.dp))
        Text(
            text = block.title.ifBlank { "Untitled" },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        PaperIconButton(icon = Res.drawable.ic_trash, contentDescription = "Remove page", onClick = onRequestDelete)
    }
}

@Composable
private fun SaveVersionDialog(
    onDismiss: () -> Unit,
    onSave: (name: String?) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save version") },
        text = {
            Column {
                Text("Keeps the note as it is now; restore it anytime from Version history.")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("version_name_input"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.takeIf { it.isNotBlank() }) },
                modifier = Modifier.testTag("version_save_confirm"),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun PageDeleteDialog(
    subPageCount: Int,
    onDismiss: () -> Unit,
    onKeep: () -> Unit,
    onDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete page") },
        text = {
            Text(
                if (subPageCount > 0) {
                    "This page has $subPageCount sub-page${if (subPageCount == 1) "" else "s"}. " +
                        "Keep them as top-level notes, or delete everything?"
                } else {
                    "Delete this page?"
                },
            )
        },
        confirmButton = {
            TextButton(onClick = onDelete) { Text(if (subPageCount > 0) "Delete all" else "Delete") }
        },
        dismissButton = {
            Row {
                if (subPageCount > 0) TextButton(onClick = onKeep) { Text("Keep sub-pages") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

// ---------------------------------------------------------------------------
// Text blocks
// ---------------------------------------------------------------------------

@Composable
private fun TextBlockRow(
    editor: BlockEditorState,
    block: TextBlock,
    number: Int?,
    modifier: Modifier = Modifier,
    onSlashCommand: (SlashCommand) -> Unit = {},
) {
    // Soft-keyboard Enter and markdown-style prefixes arrive as plain text
    // edits; both are turned into structural changes here. drop(1) skips the
    // initial loaded value so we only react to real user edits — otherwise a
    // backfilled block whose text contains newlines (a legacy multi-line
    // description) would split-cascade at load, which freezes single-threaded
    // web.
    LaunchedEffect(block.id) {
        snapshotFlow { block.state.annotatedString }
            .drop(1)
            .collect {
                editor.maybeApplyShortcut(block)
                editor.handleNewlineInserted(block)
                editor.textEdited(block)
                editor.updateSlashMenu(block)
            }
    }

    // The slash trigger also depends on the cursor (moving away dismisses the
    // menu), and cursor moves don't change annotatedString — track separately.
    LaunchedEffect(block.id) {
        snapshotFlow { block.state.selection }
            .drop(1)
            .collect { editor.updateSlashMenu(block) }
    }

    // One-shot focus handoff after splits/merges/conversions.
    val request = editor.focusRequest
    LaunchedEffect(request) {
        if (request?.blockId == block.id) {
            block.focusRequester.requestFocus()
            val length = block.state.annotatedString.length
            block.state.selection = TextRange(request.cursor.coerceIn(0, length))
            editor.focusRequest = null
        }
    }

    val baseStyle = when (block.kind) {
        TextBlockKind.HEADING1 -> TextStyle(
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 26.sp,
        )
        TextBlockKind.HEADING2 -> TextStyle(
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 22.sp,
        )
        TextBlockKind.QUOTE -> TextStyle(
            fontWeight = FontWeight.Light,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
            fontSize = 19.sp,
        )
        TextBlockKind.CODE -> TextStyle(
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 14.sp,
        )
        else -> TextStyle(
            fontWeight = FontWeight.Thin,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 20.sp,
            letterSpacing = 0.10.sp,
        )
    }
    val textStyle =
        if (block.kind == TextBlockKind.TODO && block.checked) {
            baseStyle.copy(
                textDecoration = TextDecoration.LineThrough,
                color = baseStyle.color.copy(alpha = 0.45f),
            )
        } else {
            baseStyle
        }

    // Plain holder, NOT mutableStateOf: onTextLayout fires on every layout
    // pass, and a state write there recomposes the popup, which can re-layout
    // — a busy loop that keeps Compose permanently non-idle. The popup
    // recomposes via selection/focus state anyway and reads the latest layout.
    val textLayout = remember { arrayOfNulls<TextLayoutResult>(1) }
    var linkRange by remember { mutableStateOf<TextRange?>(null) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = (block.indent * 22).dp)
            // No IntrinsicSize here: intrinsic text measurement keeps Compose
            // permanently non-idle (and burns real frames) inside LazyColumn.
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        when (block.kind) {
            TextBlockKind.TODO -> TodoCheckbox(editor, block)
            TextBlockKind.BULLET -> LeadingGlyph("•")
            TextBlockKind.NUMBERED -> LeadingGlyph("${number ?: 1}.")
            TextBlockKind.QUOTE -> QuoteBar()
            else -> {}
        }
        val codeChrome =
            if (block.kind == TextBlockKind.CODE) {
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
                    .padding(12.dp)
            } else {
                Modifier
            }
        Box(modifier = Modifier.fillMaxWidth().then(codeChrome)) {
            BasicRichTextEditor(
                state = block.state,
                textStyle = textStyle,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                onTextLayout = { textLayout[0] = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = when (block.kind) {
                            TextBlockKind.HEADING1, TextBlockKind.HEADING2 -> 6.dp
                            else -> 2.dp
                        },
                    )
                    .focusRequester(block.focusRequester)
                    .onFocusChanged { if (it.isFocused) editor.focusedBlockId = block.id }
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        // Slash menu owns navigation keys while it is open.
                        val slashSpan = editor.slashSpan.takeIf { editor.slashBlockId == block.id }
                        if (slashSpan != null) {
                            val commands = filterSlashCommands(slashSpan.query)
                            when (event.key) {
                                Key.DirectionDown -> if (commands.isNotEmpty()) {
                                    editor.slashSelection = (editor.slashSelection + 1) % commands.size
                                    return@onPreviewKeyEvent true
                                }
                                Key.DirectionUp -> if (commands.isNotEmpty()) {
                                    editor.slashSelection =
                                        (editor.slashSelection - 1 + commands.size) % commands.size
                                    return@onPreviewKeyEvent true
                                }
                                Key.Enter, Key.NumPadEnter -> {
                                    val command = commands.getOrNull(editor.slashSelection)
                                    if (command != null) {
                                        onSlashCommand(command)
                                        return@onPreviewKeyEvent true
                                    }
                                    editor.dismissSlashMenu() // no match: Enter falls through to split
                                }
                                Key.Escape -> {
                                    editor.dismissSlashMenu()
                                    return@onPreviewKeyEvent true
                                }
                                else -> {}
                            }
                        }
                        // unified undo owns the shortcut on every platform
                        if (event.key == Key.Z && (event.isCtrlPressed || event.isMetaPressed)) {
                            editor.undo()
                            return@onPreviewKeyEvent true
                        }
                        when (event.key) {
                            Key.Enter, Key.NumPadEnter ->
                                // code blocks keep Enter as a newline; the text
                                // watcher handles escape-on-double-Enter
                                if (block.kind == TextBlockKind.CODE) {
                                    false
                                } else {
                                    editor.splitAtCursor(block)
                                    true
                                }
                            Key.Backspace -> {
                                val selection = block.state.selection
                                if (selection.collapsed && selection.min == 0) {
                                    editor.mergeWithPrevious(block)
                                } else {
                                    false
                                }
                            }
                            Key.Tab ->
                                if (block.kind == TextBlockKind.CODE) {
                                    block.state.addTextAfterSelection("    ")
                                    true
                                } else {
                                    editor.changeIndent(block, if (event.isShiftPressed) -1 else 1)
                                }
                            else -> false
                        }
                    },
            )
            SelectionPopup(editor, block, textLayout[0]) { range -> linkRange = range }
            SlashMenuPopup(editor, block, textLayout[0], onSlashCommand)
        }
    }

    linkRange?.let { range ->
        LinkDialog(
            onDismiss = { linkRange = null },
            onApply = { url ->
                block.state.addLinkToTextRange(url, range)
                linkRange = null
            },
            onRemove = {
                block.state.selection = range
                block.state.removeLink()
                linkRange = null
            },
        )
    }
}

@Composable
private fun LinkDialog(onDismiss: () -> Unit, onApply: (String) -> Unit, onRemove: () -> Unit) {
    var url by remember { mutableStateOf("https://") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link") },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                singleLine = true,
                label = { Text("URL") },
            )
        },
        confirmButton = {
            TextButton(onClick = { if (url.isNotBlank()) onApply(url.trim()) }) { Text("Apply") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onRemove) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/**
 * Floating style toolbar anchored above the current text selection. Positioned
 * from the latest [TextLayoutResult]; flips below the selection when the first
 * line would push it off-screen.
 */
@Composable
private fun SelectionPopup(
    editor: BlockEditorState,
    block: TextBlock,
    layout: TextLayoutResult?,
    onLinkRequest: (TextRange) -> Unit,
) {
    if (editor.focusedBlockId != block.id || layout == null) return
    val selection = block.state.selection
    if (selection.collapsed) return
    val textLength = layout.layoutInput.text.length
    val anchor = runCatching {
        layout.getCursorRect(selection.min.coerceIn(0, textLength))
    }.getOrNull() ?: return

    val density = LocalDensity.current
    val toolbarClearancePx = with(density) { 54.dp.toPx() }
    val above = anchor.top - toolbarClearancePx
    val offset = IntOffset(
        x = anchor.left.roundToInt(),
        y = (if (above > -toolbarClearancePx) above else anchor.bottom + with(density) { 10.dp.toPx() }).roundToInt(),
    )

    Popup(offset = offset) {
        val span = block.state.currentSpanStyle
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChipButton("B", span.fontWeight == FontWeight.Bold) {
                    block.state.toggleSpanStyle(BoldStyle)
                }
                ChipButton("I", span.fontStyle == FontStyle.Italic, fontStyle = FontStyle.Italic) {
                    block.state.toggleSpanStyle(ItalicStyle)
                }
                ChipButton(
                    "U",
                    span.textDecoration?.contains(TextDecoration.Underline) == true,
                    decoration = TextDecoration.Underline,
                ) { block.state.toggleSpanStyle(UnderlineStyle) }
                ChipButton(
                    "S",
                    span.textDecoration?.contains(TextDecoration.LineThrough) == true,
                    decoration = TextDecoration.LineThrough,
                ) { block.state.toggleSpanStyle(StrikeStyle) }
                ChipButton("HL", span.background == HighlightStyle.background) {
                    block.state.toggleSpanStyle(HighlightStyle)
                }
                ChipButton("</>", block.state.isCodeSpan) { block.state.toggleCodeSpan() }
                ChipButton("Link", block.state.isLink) { onLinkRequest(selection) }
                ChipButton("Aa", false) { block.state.clearSpanStyles(selection) }
            }
        }
    }
}

/**
 * The slash command menu, anchored under the trigger's '/' character. Filtered
 * live by the query; arrow keys move [BlockEditorState.slashSelection], taps
 * execute directly. Vanishing is driven by the state: any edit or cursor move
 * that breaks the trigger clears it.
 */
@Composable
private fun SlashMenuPopup(
    editor: BlockEditorState,
    block: TextBlock,
    layout: TextLayoutResult?,
    onCommand: (SlashCommand) -> Unit,
) {
    val span = editor.slashSpan.takeIf { editor.slashBlockId == block.id } ?: return
    if (layout == null) return
    val commands = filterSlashCommands(span.query)
    if (commands.isEmpty()) return
    val textLength = layout.layoutInput.text.length
    val anchor = runCatching {
        layout.getCursorRect(span.start.coerceIn(0, textLength))
    }.getOrNull() ?: return

    val density = LocalDensity.current
    val offset = IntOffset(
        x = anchor.left.roundToInt(),
        y = (anchor.bottom + with(density) { 6.dp.toPx() }).roundToInt(),
    )
    val selected = editor.slashSelection.coerceIn(0, commands.lastIndex)

    Popup(offset = offset) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
            ),
        ) {
            Column(
                modifier = Modifier
                    .width(230.dp)
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
            ) {
                commands.forEachIndexed { index, command ->
                    val active = index == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                else MaterialTheme.colorScheme.surface,
                            )
                            .clickable { onCommand(command) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = command.glyph,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.width(34.dp),
                        )
                        Text(
                            text = command.label,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

/** A real, tappable checkbox — works without entering text-edit mode. */
@Composable
private fun TodoCheckbox(editor: BlockEditorState, block: TextBlock) {
    val fill by animateColorAsState(
        if (block.checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0f),
    )
    val scale by animateFloatAsState(if (block.checked) 1f else 0.6f)
    Box(
        modifier = Modifier
            .padding(top = 5.dp, end = 10.dp)
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
            .background(fill)
            .clickable { editor.toggleTodo(block) },
        contentAlignment = Alignment.Center,
    ) {
        if (block.checked) {
            Icon(
                painter = painterResource(Res.drawable.ic_check),
                contentDescription = "Toggle done",
                tint = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(16.dp)
                    .scale(scale),
            )
        }
    }
}

@Composable
private fun LeadingGlyph(glyph: String) {
    Text(
        text = glyph,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 20.sp,
        modifier = Modifier
            .defaultMinSize(minWidth = 26.dp)
            .padding(top = 2.dp, end = 6.dp),
    )
}

@Composable
private fun QuoteBar() {
    // Fixed height (one text line) rather than fillMaxHeight: stretching would
    // need IntrinsicSize on the row, which keeps Compose busy forever.
    Box(
        modifier = Modifier
            .padding(top = 4.dp, end = 12.dp)
            .width(3.dp)
            .height(22.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
    )
}

@Composable
private fun DividerBlockItem(editor: BlockEditorState, block: DividerBlock, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { block.selected = !block.selected }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f, true)
                .height(2.dp)
                .clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.outline.copy(alpha = if (block.selected) 0.9f else 0.35f),
                ),
        )
        if (block.selected) {
            PaperIconButton(icon = Res.drawable.ic_trash, contentDescription = "Remove divider") {
                editor.removeBlock(block)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Media blocks
// ---------------------------------------------------------------------------

@Composable
private fun ImageBlockItem(
    editor: BlockEditorState,
    block: ImageBlock,
    ref: MediaRef?,
    dragState: DragDropState,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val height by animateDpAsState(if (block.expanded) 280.dp else 160.dp)
    val caption = if (ref != null) "Image · tap to view" else "Image placeholder"
    MediaFrame(editor, block, dragState, modifier, height = height, caption = caption) {
        if (ref != null && ref.uri.isNotBlank()) {
            Image(
                painter = rememberAsyncImagePainter(model = ref.uri),
                contentDescription = "Image block",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onOpen),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f),
                            ),
                        ),
                    )
                    .clickable(onClick = onOpen),
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_image),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(42.dp)
                        .alpha(0.9f),
                )
            }
        }
    }
}

/**
 * Shared chrome for media blocks: user-set width, a ⠿ drag handle for
 * reordering, a right-edge drag handle for width resize, and a delete button.
 */
@Composable
private fun MediaFrame(
    editor: BlockEditorState,
    block: MediaBlock,
    dragState: DragDropState,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp,
    caption: String,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        val maxWidthPx = constraints.maxWidth.toFloat()
        Box(
            modifier = Modifier
                .fillMaxWidth(block.widthFraction)
                .height(height)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            content()
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
            )
            // Reorder: drag this handle up/down.
            Text(
                text = "⠿",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .pointerInput(block.id) {
                        detectDragGestures(
                            onDragStart = {
                                editor.recordSnapshot()
                                dragState.onDragStart(block.id)
                            },
                            onDragEnd = {
                                dragState.onDragEnd()
                                editor.notifyStructuralChange()
                            },
                            onDragCancel = {
                                dragState.onDragEnd()
                                editor.notifyStructuralChange()
                            },
                        ) { change, amount ->
                            change.consume()
                            dragState.onDrag(amount.y)
                        }
                    },
            )
            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                PaperIconButton(icon = Res.drawable.ic_trash, contentDescription = "Remove block") {
                    editor.removeBlock(block)
                }
            }
            // Width resize: drag the right-edge pill.
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(22.dp)
                    .pointerInput(block.id) {
                        detectHorizontalDragGestures(
                            onDragStart = { editor.recordSnapshot() },
                            onDragEnd = { editor.notifyStructuralChange() },
                            onDragCancel = { editor.notifyStructuralChange() },
                        ) { change, amount ->
                            change.consume()
                            block.widthFraction =
                                (block.widthFraction + amount / maxWidthPx).coerceIn(0.35f, 1f)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                )
            }
        }
    }
}

@Composable
private fun DoodleBlockItem(
    editor: BlockEditorState,
    block: DoodleBlock,
    ref: MediaRef?,
    dragState: DragDropState,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stroke = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary
    val borderColor by animateColorAsState(
        if (block.selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
    )
    MediaFrame(
        editor,
        block,
        dragState,
        modifier,
        height = 150.dp,
        caption = if (ref != null) "Doodle · tap to edit" else "Doodle placeholder",
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(if (block.selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
                .clickable(onClick = onOpen),
        ) {
            // Doodles are vector: draw their strokes read-only (tap opens the
            // editor). Placeholder only until the strokes have loaded.
            if (!ref?.rawText.isNullOrBlank()) {
                InlineDoodlePreview(
                    rawText = ref!!.rawText!!,
                    fallbackBgColor = MaterialTheme.colorScheme.surface,
                    onOpen = onOpen,
                )
            } else {
                SampleDoodleStrokes(stroke, accent)
            }
        }
    }
}

/** Placeholder strokes for doodle blocks with no rendered file yet. */
@Composable
private fun SampleDoodleStrokes(
    stroke: androidx.compose.ui.graphics.Color,
    accent: androidx.compose.ui.graphics.Color,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Sample strokes standing in for drawbox content.
            val wave = Path().apply {
                moveTo(w * 0.08f, h * 0.62f)
                cubicTo(w * 0.22f, h * 0.18f, w * 0.34f, h * 0.95f, w * 0.48f, h * 0.48f)
                cubicTo(w * 0.60f, h * 0.12f, w * 0.72f, h * 0.80f, w * 0.90f, h * 0.38f)
            }
            drawPath(wave, stroke, style = Stroke(width = 6f))
            val loop = Path().apply {
                moveTo(w * 0.18f, h * 0.80f)
                cubicTo(w * 0.30f, h * 0.55f, w * 0.52f, h * 0.55f, w * 0.44f, h * 0.82f)
                cubicTo(w * 0.38f, h * 0.98f, w * 0.26f, h * 0.95f, w * 0.18f, h * 0.80f)
            }
            drawPath(loop, accent, style = Stroke(width = 4f))
            drawCircle(accent, radius = 7f, center = Offset(w * 0.82f, h * 0.70f))
        }
    }
}

// ---------------------------------------------------------------------------
// Toolbar
// ---------------------------------------------------------------------------

private val BoldStyle = SpanStyle(fontWeight = FontWeight.Bold)
private val ItalicStyle = SpanStyle(fontStyle = FontStyle.Italic)
private val UnderlineStyle = SpanStyle(textDecoration = TextDecoration.Underline)
private val StrikeStyle = SpanStyle(textDecoration = TextDecoration.LineThrough)

/**
 * Expressive-styled expandable floating toolbar for the editor. Collapsed, it's
 * just the vibrant round toggle; tapping it reveals the full formatting rail
 * (horizontally scrollable) to its left, then collapses it again. Replaces the
 * old full-width bottom `BlockToolbar` — same actions and content descriptions.
 *
 * Hand-rolled on stable primitives: the M3 Expressive `HorizontalFloatingToolbar`
 * isn't public yet in the pinned CMP material3 (its opt-in is still internal).
 * Swap this body for that component once the Compose stack is bumped.
 */
@Composable
private fun EditorFloatingToolbar(
    editor: BlockEditorState,
    onAddMedia: () -> Unit,
    onAi: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val focused = editor.focusedTextBlock
    val span = focused?.state?.currentSpanStyle

    Surface(
        // Expanded, the pill spans the width so the scrolling rail can't push
        // the always-visible +/toggle off-screen; collapsed, it hugs them.
        modifier = modifier.then(if (expanded) Modifier.fillMaxWidth() else Modifier),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = expanded,
                // Take only the leftover width (after +/toggle) and scroll within it.
                modifier = Modifier.weight(1f, fill = false),
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut(),
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChipButton("↶", editor.canUndo) { editor.undo() }
                    ChipDivider()
                    ChipButton("☑", focused?.kind == TextBlockKind.TODO) { editor.convertFocused(TextBlockKind.TODO) }
                    ChipButton("•", focused?.kind == TextBlockKind.BULLET) { editor.convertFocused(TextBlockKind.BULLET) }
                    ChipButton("1.", focused?.kind == TextBlockKind.NUMBERED) { editor.convertFocused(TextBlockKind.NUMBERED) }
                    ChipButton("H1", focused?.kind == TextBlockKind.HEADING1) { editor.convertFocused(TextBlockKind.HEADING1) }
                    ChipButton("H2", focused?.kind == TextBlockKind.HEADING2) { editor.convertFocused(TextBlockKind.HEADING2) }
                    ChipButton("❝", focused?.kind == TextBlockKind.QUOTE) { editor.convertFocused(TextBlockKind.QUOTE) }
                    ChipButton("```", focused?.kind == TextBlockKind.CODE) { editor.convertFocused(TextBlockKind.CODE) }
                    ChipDivider()
                    ChipButton("⇤", false) { focused?.let { editor.changeIndent(it, -1) } }
                    ChipButton("⇥", false) { focused?.let { editor.changeIndent(it, 1) } }
                    ChipDivider()
                    ChipButton("B", span?.fontWeight == FontWeight.Bold) { focused?.state?.toggleSpanStyle(BoldStyle) }
                    ChipButton("I", span?.fontStyle == FontStyle.Italic, fontStyle = FontStyle.Italic) {
                        focused?.state?.toggleSpanStyle(ItalicStyle)
                    }
                    ChipButton(
                        "U",
                        span?.textDecoration?.contains(TextDecoration.Underline) == true,
                        decoration = TextDecoration.Underline,
                    ) { focused?.state?.toggleSpanStyle(UnderlineStyle) }
                    ChipButton(
                        "S",
                        span?.textDecoration?.contains(TextDecoration.LineThrough) == true,
                        decoration = TextDecoration.LineThrough,
                    ) { focused?.state?.toggleSpanStyle(StrikeStyle) }
                    ChipButton("HL", span?.background == HighlightStyle.background) {
                        focused?.state?.toggleSpanStyle(HighlightStyle)
                    }
                    ChipButton("</>", focused?.state?.isCodeSpan == true) { focused?.state?.toggleCodeSpan() }
                    ChipDivider()
                    ChipButton("―", false) { editor.insertAfterFocused(DividerBlock()) }
                }
            }
            // Primary actions stay visible in both states; the rail above holds
            // the formatting controls that expand/collapse.
            ChipButton("+", false, contentDescription = "Note options", onClick = onAddMedia)
            if (onAi != null) ChipButton("✨", false, contentDescription = "AI", onClick = onAi)
            // Vibrant round toggle — the collapsed-state affordance.
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { expanded = !expanded }
                    .semantics { this.contentDescription = if (expanded) "Hide formatting" else "Formatting" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (expanded) "×" else "Aa",
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun ChipButton(
    label: String,
    active: Boolean,
    fontStyle: FontStyle = FontStyle.Normal,
    decoration: TextDecoration? = null,
    contentDescription: String? = null,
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
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            )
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
private fun ChipDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .height(20.dp)
            .width(1.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    )
}

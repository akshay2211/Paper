@file:OptIn(ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.Surface
import io.ak1.paper.core.designsystem.warmAccentColors
import io.ak1.paper.core.ui.NotesListComponent
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.app_name
import io.ak1.paper.core.ui.generated.resources.default_folder_name
import io.ak1.paper.core.ui.generated.resources.delete_folder
import io.ak1.paper.core.ui.generated.resources.delete_folder_message
import io.ak1.paper.core.ui.generated.resources.empty_notes_hint
import io.ak1.paper.core.ui.generated.resources.folder_name_hint
import io.ak1.paper.core.ui.generated.resources.folders
import io.ak1.paper.core.ui.generated.resources.ic_edit
import io.ak1.paper.core.ui.generated.resources.ic_feather
import io.ak1.paper.core.ui.generated.resources.ic_folder
import io.ak1.paper.core.ui.generated.resources.ic_more
import io.ak1.paper.core.ui.generated.resources.ic_search
import io.ak1.paper.core.ui.generated.resources.ic_sparkle
import io.ak1.paper.core.ui.generated.resources.lavishly_yours_regular
import io.ak1.paper.core.ui.generated.resources.new_folder
import io.ak1.paper.core.ui.generated.resources.note_deleted
import io.ak1.paper.core.ui.generated.resources.rename_folder
import io.ak1.paper.core.ui.generated.resources.undo
import io.ak1.paper.domain.ai.AiService
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Folder
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

val fabShape = RoundedCornerShape(30)
const val darkerToneIndex = 7
const val lighterToneIndex = 1

@Composable
fun HomeScreen(
    isDark: Boolean,
    scrollState: LazyListState,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onNewNote: (folderId: String) -> Unit,
    onOpenNote: (noteId: String) -> Unit,
    onAsk: () -> Unit = {},
) {
    val homeViewModel = koinViewModel<HomeViewModel>()
    // Ask-my-notes entry shows only while an AI path exists (account or key).
    val aiAvailable by koinInject<AiService>().available.collectAsState(initial = false)
    val uiState by homeViewModel.uiState.collectAsState()
    val pendingDeletion by homeViewModel.pendingDeletion.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val noteDeletedLabel = stringResource(Res.string.note_deleted)
    val undoLabel = stringResource(Res.string.undo)

    LaunchedEffect(pendingDeletion) {
        if (pendingDeletion == null) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = noteDeletedLabel,
            actionLabel = undoLabel,
        )
        when (result) {
            SnackbarResult.ActionPerformed -> homeViewModel.onEvent(HomeEvent.UndoDelete)
            SnackbarResult.Dismissed -> homeViewModel.onEvent(HomeEvent.DismissUndo)
        }
    }
    val randomInt = koinInject<Int>()
    val appName = stringResource(Res.string.app_name)
    val defaultFolderName = stringResource(Res.string.default_folder_name)

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val accent = warmAccentColors[randomInt % warmAccentColors.size]
    val headerColor = accent[if (isDark) lighterToneIndex else darkerToneIndex]
    val tintColor = accent[if (isDark) darkerToneIndex else lighterToneIndex]

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var folderDialog by remember { mutableStateOf<FolderDialog?>(null) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerState = drawerState) {
                FolderDrawer(
                    folders = uiState.folders,
                    selectedFolderId = uiState.selectedFolderId,
                    defaultFolderName = defaultFolderName,
                    onSelect = { folderId ->
                        homeViewModel.onEvent(HomeEvent.SelectFolder(folderId))
                        scope.launch { drawerState.close() }
                    },
                    // Dialogs open over the list, not the drawer — and only
                    // after the close animation settles: opening a second
                    // window mid-animation can strand the first window's
                    // frame clock (visible as a permanent busy state in tests).
                    onCreate = {
                        scope.launch {
                            drawerState.close()
                            folderDialog = FolderDialog.Create
                        }
                    },
                    onManage = { folder ->
                        scope.launch {
                            drawerState.close()
                            folderDialog = FolderDialog.Manage(folder)
                        }
                    },
                )
            }
        },
    ) {
        Scaffold(
            modifier = Modifier
                .navigationBarsPadding()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                LargeTopAppBar(
                    title = {
                        Text(
                            // The default folder keeps the wordmark; a selected
                            // folder titles the screen with its own name.
                            text = if (uiState.isDefaultFolder) appName else uiState.selectedFolder?.name ?: appName,
                            style = MaterialTheme.typography.displaySmall,
                            color = headerColor,
                            fontFamily = FontFamily(Font(Res.font.lavishly_yours_regular)),
                        )
                    },
                    navigationIcon = {
                        PaperIconButton(icon = Res.drawable.ic_folder, contentDescription = "Folders") {
                            scope.launch { drawerState.open() }
                        }
                    },
                    actions = {
                        if (aiAvailable) {
                            PaperIconButton(icon = Res.drawable.ic_sparkle, contentDescription = "Ask your notes", onClick = onAsk)
                        }
                        PaperIconButton(icon = Res.drawable.ic_search, contentDescription = "Search", onClick = onSearch)
                        PaperIconButton(icon = Res.drawable.ic_more, contentDescription = "Settings", onClick = onSettings)
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    modifier = Modifier.navigationBarsPadding(),
                    onClick = { onNewNote(uiState.selectedFolderId) },
                    shape = fabShape,
                    containerColor = headerColor,
                ) {
                    Image(
                        painter = painterResource(Res.drawable.ic_feather),
                        contentDescription = "New note",
                        colorFilter = ColorFilter.tint(tintColor),
                    )
                }
            },
        ) { paddingValues ->
            NotesListComponent(
                notes = uiState.notes,
                isEmpty = uiState.isEmpty,
                headerColor = headerColor,
                scrollState = scrollState,
                padding = paddingValues,
                emptyHint = stringResource(Res.string.empty_notes_hint),
                pendingSyncNoteIds = uiState.pendingSyncNoteIds,
                onDelete = { homeViewModel.onEvent(HomeEvent.DeleteNote(it)) },
                onClick = { onOpenNote(it.note.noteId) },
            )
        }
    }

    when (val dialog = folderDialog) {
        FolderDialog.Create -> FolderNameDialog(
            title = stringResource(Res.string.new_folder),
            initial = "",
            onDismiss = { folderDialog = null },
            onApply = { name ->
                homeViewModel.onEvent(HomeEvent.CreateFolder(name))
                folderDialog = null
            },
        )
        is FolderDialog.Manage -> FolderNameDialog(
            title = stringResource(Res.string.rename_folder),
            initial = dialog.folder.name,
            onDismiss = { folderDialog = null },
            onApply = { name ->
                homeViewModel.onEvent(HomeEvent.RenameFolder(dialog.folder.id, name))
                folderDialog = null
            },
            onDelete = { folderDialog = FolderDialog.ConfirmDelete(dialog.folder) },
        )
        is FolderDialog.ConfirmDelete -> PaperDialog(onDismiss = { folderDialog = null }) {
            Text(
                text = stringResource(Res.string.delete_folder),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(Res.string.delete_folder_message),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = { folderDialog = null }) { Text("Cancel") }
                TextButton(
                    onClick = {
                        homeViewModel.onEvent(HomeEvent.DeleteFolder(dialog.folder.id))
                        folderDialog = null
                    },
                ) { Text("Delete") }
            }
        }
        null -> {}
    }
}

/**
 * Plain window dialog (ui.window.Dialog + Surface), the same construction the
 * editor's delete confirmation uses — unlike material3 AlertDialog it stays
 * test-idle under Robolectric.
 */
@Composable
private fun PaperDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(20.dp), content = content)
        }
    }
}

private sealed interface FolderDialog {
    data object Create : FolderDialog
    data class Manage(val folder: Folder) : FolderDialog
    data class ConfirmDelete(val folder: Folder) : FolderDialog
}

@Composable
private fun FolderDrawer(
    folders: List<Folder>,
    selectedFolderId: String,
    defaultFolderName: String,
    onSelect: (String) -> Unit,
    onCreate: () -> Unit,
    onManage: (Folder) -> Unit,
) {
    Column(
        modifier = Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
    ) {
        Text(
            text = stringResource(Res.string.folders),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        NavigationDrawerItem(
            label = { Text(defaultFolderName) },
            icon = { DrawerFolderIcon() },
            selected = selectedFolderId == DEFAULT_FOLDER_ID,
            onClick = { onSelect(DEFAULT_FOLDER_ID) },
        )
        folders.forEach { folder ->
            NavigationDrawerItem(
                label = { Text(folder.name, maxLines = 1) },
                icon = { DrawerFolderIcon() },
                badge = {
                    PaperIconButton(
                        icon = Res.drawable.ic_edit,
                        contentDescription = "Edit ${folder.name}",
                    ) { onManage(folder) }
                },
                selected = selectedFolderId == folder.id,
                onClick = { onSelect(folder.id) },
            )
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
        NavigationDrawerItem(
            label = { Text(stringResource(Res.string.new_folder)) },
            icon = { Text("+", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) },
            selected = false,
            onClick = onCreate,
        )
    }
}

@Composable
private fun DrawerFolderIcon() {
    Icon(
        painter = painterResource(Res.drawable.ic_folder),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun FolderNameDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf(initial) }
    PaperDialog(onDismiss = onDismiss) {
        Text(text = title, style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            singleLine = true,
            label = { Text(stringResource(Res.string.folder_name_hint)) },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            if (onDelete != null) {
                TextButton(onClick = onDelete) { Text(stringResource(Res.string.delete_folder)) }
            }
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(onClick = { if (name.isNotBlank()) onApply(name) }) { Text("Save") }
        }
    }
}

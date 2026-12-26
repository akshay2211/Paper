@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.ak1.paper.feature.home.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.ic_folder
import io.ak1.paper.core.ui.generated.resources.ic_more
import io.ak1.paper.core.ui.generated.resources.ic_sparkle
import io.ak1.paper.domain.model.Folder
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * The dark card-sheet home: textured background, display header, folder pills,
 * and a staggered card grid, with a floating add/search cluster. Pure UI — every
 * callback maps to the existing HomeScreen wiring.
 */
@Composable
fun HomeDarkContent(
    title: String,
    folders: List<Folder>,
    selectedFolderId: String,
    defaultFolderName: String,
    notes: List<NoteWithDoodleAndImage>,
    emptyHint: String,
    columns: Int,
    aiAvailable: Boolean,
    pendingSyncNoteIds: Set<String>?,
    onSelectFolder: (String) -> Unit,
    onOpenNote: (NoteWithDoodleAndImage) -> Unit,
    onDeleteNote: (NoteWithDoodleAndImage) -> Unit,
    onOpenFolders: () -> Unit,
    onSettings: () -> Unit,
    onAsk: () -> Unit,
    onNewNote: () -> Unit,
    onSearch: () -> Unit,
) {
    val palette = LocalCardPalette.current
    val gridState = rememberLazyStaggeredGridState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .dotGrid(MaterialTheme.colorScheme.onBackground.copy(alpha = HomeTokens.DotAlpha)),
    ) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(columns),
            state = gridState,
            contentPadding = PaddingValues(
                start = HomeTokens.ScreenPadding,
                end = HomeTokens.ScreenPadding,
                bottom = 120.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(HomeTokens.CardGap),
            verticalItemSpacing = HomeTokens.CardGap,
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
        ) {
            item(span = StaggeredGridItemSpan.FullLine) {
                Header(
                    title = title,
                    aiAvailable = aiAvailable,
                    scrollProvider = { gridState.firstVisibleItemScrollOffset.toFloat() },
                    firstItemProvider = { gridState.firstVisibleItemIndex },
                    onOpenFolders = onOpenFolders,
                    onSettings = onSettings,
                    onAsk = onAsk,
                )
            }
            item(span = StaggeredGridItemSpan.FullLine) {
                Column {
                    FolderPills(
                        folders = folders,
                        selectedId = selectedFolderId,
                        defaultName = defaultFolderName,
                        selectedCount = notes.size,
                        onSelect = onSelectFolder,
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }
            itemsIndexed(notes, key = { _, n -> n.note.noteId }) { index, note ->
                NoteCard(
                    note = note,
                    colors = palette[index % palette.size],
                    onClick = { onOpenNote(note) },
                    onLongClick = { onDeleteNote(note) },
                    pendingSyncNoteIds = pendingSyncNoteIds,
                    modifier = Modifier.staggeredEntrance(index).animateItem(),
                )
            }
            if (notes.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Text(
                        text = emptyHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }

        HomeFabCluster(
            onAdd = onNewNote,
            onSecondary = onSearch,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        )
    }
}

@Composable
private fun Header(
    title: String,
    aiAvailable: Boolean,
    scrollProvider: () -> Float,
    firstItemProvider: () -> Int,
    onOpenFolders: () -> Unit,
    onSettings: () -> Unit,
    onAsk: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    // Title shrinks and rises slightly as the grid scrolls under it.
                    val scrolled = if (firstItemProvider() == 0) scrollProvider() else 400f
                    val t = (scrolled / 400f).coerceIn(0f, 1f)
                    val s = 1f - 0.16f * t
                    scaleX = s; scaleY = s
                    translationY = -16f * t
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                    alpha = 1f - 0.25f * t
                },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (aiAvailable) CircleIconButton(Res.drawable.ic_sparkle, "Ask your notes", onAsk)
            CircleIconButton(Res.drawable.ic_folder, "Folders", onOpenFolders)
            CircleIconButton(Res.drawable.ic_more, "Settings", onSettings)
        }
    }
}

@Composable
private fun CircleIconButton(icon: DrawableResource, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(HomeTokens.ControlSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Staggered entrance: fade + rise, delayed by item index (capped). */
@Composable
private fun Modifier.staggeredEntrance(index: Int): Modifier {
    var shown by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(if (shown) 1f else 0f)
    LaunchedEntrance(index) { shown = true }
    val rise = HomeTokens.EntranceRise
    return this.graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * rise.toPx()
    }
}

@Composable
private fun LaunchedEntrance(index: Int, onShow: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        delay((index.coerceAtMost(8) * HomeTokens.EntranceStaggerMs).toLong())
        onShow()
    }
}

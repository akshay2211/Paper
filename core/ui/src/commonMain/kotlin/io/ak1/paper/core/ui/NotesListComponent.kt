package io.ak1.paper.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.rememberAsyncImagePainter
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.ic_not_found
import io.ak1.paper.core.ui.generated.resources.ic_not_found_three
import io.ak1.paper.core.ui.generated.resources.ic_not_found_tint
import io.ak1.paper.core.ui.generated.resources.ic_check
import io.ak1.paper.core.ui.generated.resources.ic_refresh
import io.ak1.paper.core.ui.generated.resources.ic_trash
import io.ak1.paper.core.ui.generated.resources.image_desc
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.model.getUriList
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun NotesListComponent(
    notes: List<NoteWithDoodleAndImage>,
    isEmpty: Boolean,
    headerColor: Color,
    scrollState: LazyListState = rememberLazyListState(),
    padding: PaddingValues,
    emptyHint: String? = null,
    /** Notes awaiting sync; null = sync inactive, show no indicator at all. */
    pendingSyncNoteIds: Set<String>? = null,
    onDelete: ((NoteWithDoodleAndImage) -> Unit)? = null,
    onClick: (NoteWithDoodleAndImage) -> Unit,
) {
    Column {
        LazyColumn(modifier = Modifier.padding(padding), state = scrollState) {
            items(notes, key = { it.note.noteId }) { element ->
                val syncState = pendingSyncNoteIds?.let { pending ->
                    if (element.note.noteId in pending) NoteSyncState.PENDING else NoteSyncState.SYNCED
                }
                if (onDelete == null) {
                    NoteView(element, syncState) { onClick(it) }
                } else {
                    SwipeToDeleteNote(element, syncState, onDelete) { onClick(it) }
                }
            }
        }
        if (isEmpty) {
            Column(
                modifier = Modifier.weight(1f, true),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PlaceHolderBox(
                    modifier = Modifier
                        .weight(1f, true)
                        .padding(60.dp),
                    colorFilter = ColorFilter.tint(headerColor),
                )
                if (emptyHint != null) {
                    Text(
                        text = emptyHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.padding(bottom = 48.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PlaceHolderBox(modifier: Modifier, colorFilter: ColorFilter) {
    Box(modifier = modifier) {
        val fillMax = Modifier.fillMaxSize()
        val desc = stringResource(Res.string.image_desc)
        Image(painter = painterResource(Res.drawable.ic_not_found), contentDescription = desc, alignment = Alignment.Center, modifier = fillMax)
        Image(painter = painterResource(Res.drawable.ic_not_found_tint), contentDescription = desc, alignment = Alignment.Center, modifier = fillMax, colorFilter = colorFilter)
        Image(painter = painterResource(Res.drawable.ic_not_found_three), contentDescription = desc, alignment = Alignment.Center, modifier = fillMax)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteNote(
    element: NoteWithDoodleAndImage,
    syncState: NoteSyncState?,
    onDelete: (NoteWithDoodleAndImage) -> Unit,
    onClick: (NoteWithDoodleAndImage) -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        // report the delete and snap back: the row disappears when the data updates
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled) onDelete(element)
            false
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp, 8.dp),
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_trash),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .align(
                            if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                                Alignment.CenterStart
                            } else {
                                Alignment.CenterEnd
                            },
                        )
                        .padding(24.dp, 0.dp),
                )
            }
        },
    ) {
        NoteView(element, syncState, onClick)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteView(
    element: NoteWithDoodleAndImage,
    syncState: NoteSyncState? = null,
    callback: (NoteWithDoodleAndImage) -> Unit,
) {
    val hasMedia = element.doodleList.isNotEmpty() || element.imageList.isNotEmpty()
    val hasDescription = element.note.description.trim().isNotBlank()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp, 8.dp),
        shape = RoundedCornerShape(10),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        onClick = { callback(element) },
    ) {
        Column {
            if (hasMedia) ImageGridView(element)
            if (hasDescription) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = element.note.description.trim().gridTrim(),
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    VerticalSpacer(7.dp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = element.note.updatedOn.timeAgo(),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        SyncStateDot(syncState)
                    }
                }
            } else if (hasMedia && syncState != null) {
                // media-only card: anchor the indicator under the grid
                Row(modifier = Modifier.padding(14.dp, 8.dp)) {
                    SyncStateDot(syncState, padStart = false)
                }
            }
        }
    }
}

/**
 * Minimal per-note sync state: a small check once everything reached the
 * server, a hollow dot while anything (text, media rows, image bytes) is
 * still local-only. Rendered only when sync is active.
 */
enum class NoteSyncState { SYNCED, PENDING }

@Composable
private fun SyncStateDot(state: NoteSyncState?, padStart: Boolean = true) {
    if (state == null) return
    Icon(
        painter = painterResource(
            if (state == NoteSyncState.SYNCED) Res.drawable.ic_check else Res.drawable.ic_refresh,
        ),
        contentDescription = if (state == NoteSyncState.SYNCED) "Synced" else "Waiting to sync",
        tint = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .padding(start = if (padStart) 6.dp else 0.dp)
            .height(12.dp),
    )
}

@Composable
fun ImageGridView(element: NoteWithDoodleAndImage) {
    val defaultHeight = 120.dp
    val doodleRenderer = LocalDoodleRenderer.current
    Box {
        val list = element.getUriList()
        Row {
            list.forEachIndexed { index, clickableUri ->
                if (index == 3) return@forEachIndexed
                val tileModifier = Modifier
                    .height(defaultHeight)
                    .fillMaxWidth()
                    .weight(1f, true)
                val rawText = clickableUri.rawText
                if (clickableUri.isDoodle && doodleRenderer != null && !rawText.isNullOrEmpty()) {
                    // Doodles draw from their strokes, not a PNG.
                    doodleRenderer(rawText, tileModifier)
                } else {
                    Image(
                        painter = rememberAsyncImagePainter(model = clickableUri.uri),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = tileModifier,
                    )
                }
            }
        }
        if (element.note.description.trim().isEmpty()) {
            Text(
                text = element.note.updatedOn.timeAgo(),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp),
            )
        }
    }
}

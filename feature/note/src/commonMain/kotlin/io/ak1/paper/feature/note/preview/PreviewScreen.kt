@file:OptIn(ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.note.preview

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.rememberAsyncImagePainter
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.ic_back
import io.ak1.paper.core.ui.generated.resources.ic_edit
import io.ak1.paper.core.ui.generated.resources.ic_trash
import io.ak1.paper.core.ui.generated.resources.media_deleted
import io.ak1.paper.feature.note.doodle.DoodleStrokesView
import io.ak1.paper.feature.note.platform.rememberShowMessage
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun PreviewScreen(
    noteId: String,
    initialIndex: Int,
    onEditDoodle: (doodleId: String) -> Unit,
    backPress: () -> Unit,
) {
    val lazyListState = rememberLazyListState()
    val previewViewModel = koinViewModel<PreviewViewModel>(parameters = { parametersOf(noteId, initialIndex) })
    val uiState by previewViewModel.uiState.collectAsState()
    val showMessage = rememberShowMessage()
    val mediaDeletedMessage = stringResource(Res.string.media_deleted)

    LaunchedEffect(uiState.selection) {
        lazyListState.scrollToItem(uiState.selection)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LazyRow(
            state = lazyListState,
            flingBehavior = rememberSnapFlingBehavior(lazyListState),
        ) {
            items(uiState.list) { item ->
                val pageModifier = Modifier
                    .fillParentMaxWidth()
                    .fillMaxSize()
                val rawText = item.rawText
                if (item.isDoodle && !rawText.isNullOrEmpty()) {
                    // Doodles render from their strokes, not a PNG.
                    DoodleStrokesView(rawText = rawText, modifier = pageModifier)
                } else {
                    Image(
                        painter = rememberAsyncImagePainter(model = item.uri),
                        contentScale = ContentScale.FillWidth,
                        contentDescription = null,
                        modifier = pageModifier,
                    )
                }
            }
        }
        val item = uiState.list.getOrNull(lazyListState.firstVisibleItemIndex)

        TopAppBar(
            modifier = Modifier.statusBarsPadding(),
            title = {},
            navigationIcon = { PaperIconButton(icon = Res.drawable.ic_back, contentDescription = "Back", onClick = backPress) },
            actions = {
                if (item?.isDoodle == true) {
                    PaperIconButton(icon = Res.drawable.ic_edit, contentDescription = "Edit doodle") {
                        onEditDoodle(item.id)
                    }
                }
                PaperIconButton(icon = Res.drawable.ic_trash, contentDescription = "Delete media") {
                    item?.let {
                        previewViewModel.onEvent(PreviewEvent.DeleteMedia(it.isDoodle, it.id))
                    }
                    showMessage(mediaDeletedMessage)
                    if (uiState.list.size <= 1) backPress()
                }
            },
        )
    }
}

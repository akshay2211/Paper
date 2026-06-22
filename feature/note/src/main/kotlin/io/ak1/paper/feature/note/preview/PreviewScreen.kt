@file:OptIn(ExperimentalSnapperApi::class, ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.note.preview

import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.ui.platform.LocalContext
import coil.compose.rememberAsyncImagePainter
import dev.chrisbanes.snapper.ExperimentalSnapperApi
import dev.chrisbanes.snapper.rememberSnapperFlingBehavior
import io.ak1.paper.core.ui.Destinations
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.R
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun PreviewScreen(navigateTo: (String) -> Unit, backPress: () -> Unit) {
    val lazyListState = rememberLazyListState()
    val previewViewModel = koinViewModel<PreviewViewModel>()
    val uiState by previewViewModel.uiState.collectAsState()
    val context = LocalContext.current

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
            flingBehavior = rememberSnapperFlingBehavior(lazyListState),
        ) {
            items(uiState.list) { item ->
                Image(
                    painter = rememberAsyncImagePainter(model = item.uri),
                    contentScale = ContentScale.FillWidth,
                    contentDescription = null,
                    modifier = Modifier
                        .fillParentMaxWidth()
                        .fillMaxSize(),
                )
            }
        }
        val item = uiState.list.getOrNull(lazyListState.firstVisibleItemIndex)

        TopAppBar(
            modifier = Modifier.statusBarsPadding(),
            title = {},
            navigationIcon = { PaperIconButton(id = R.drawable.ic_back, onClick = backPress) },
            actions = {
                if (item?.isDoodle == true) {
                    PaperIconButton(id = R.drawable.ic_edit) {
                        previewViewModel.onEvent(PreviewEvent.SetDoodleId(item.id))
                        navigateTo(Destinations.DOODLE_ROUTE)
                    }
                }
                PaperIconButton(id = R.drawable.ic_trash) {
                    item?.let {
                        previewViewModel.onEvent(PreviewEvent.DeleteMedia(it.isDoodle, it.id))
                    }
                    Toast.makeText(context, R.string.media_deleted, Toast.LENGTH_SHORT).show()
                    if (uiState.list.size <= 1) backPress()
                }
            },
        )
    }
}

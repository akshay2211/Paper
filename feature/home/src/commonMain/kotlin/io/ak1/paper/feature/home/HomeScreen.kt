@file:OptIn(ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontFamily
import io.ak1.paper.core.designsystem.colorArray
import io.ak1.paper.core.ui.Destinations
import io.ak1.paper.core.ui.NotesListComponent
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.app_name
import io.ak1.paper.core.ui.generated.resources.empty_notes_hint
import io.ak1.paper.core.ui.generated.resources.ic_feather
import io.ak1.paper.core.ui.generated.resources.ic_more
import io.ak1.paper.core.ui.generated.resources.ic_search
import io.ak1.paper.core.ui.generated.resources.lavishly_yours_regular
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

val fabShape = RoundedCornerShape(30)
const val darkerToneIndex = 7
const val lighterToneIndex = 1

@Composable
fun HomeScreen(isDark: Boolean, scrollState: LazyListState, navigateTo: (String) -> Unit) {
    val homeViewModel = koinViewModel<HomeViewModel>()
    val uiState by homeViewModel.uiState.collectAsState()
    val randomInt = koinInject<Int>()
    val appName = stringResource(Res.string.app_name)

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val headerColor = colorArray[randomInt][if (isDark) lighterToneIndex else darkerToneIndex]
    val tintColor = colorArray[randomInt][if (isDark) darkerToneIndex else lighterToneIndex]

    Scaffold(
        modifier = Modifier
            .navigationBarsPadding()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.displaySmall,
                        color = headerColor,
                        fontFamily = FontFamily(Font(Res.font.lavishly_yours_regular)),
                    )
                },
                actions = {
                    PaperIconButton(icon = Res.drawable.ic_search, contentDescription = "Search") {
                        navigateTo(Destinations.SEARCH_ROUTE)
                    }
                    PaperIconButton(icon = Res.drawable.ic_more, contentDescription = "Settings") {
                        navigateTo(Destinations.SETTING_ROUTE)
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                modifier = Modifier.navigationBarsPadding(),
                onClick = {
                    homeViewModel.onEvent(HomeEvent.OpenNewNote)
                    navigateTo(Destinations.NOTE_ROUTE)
                },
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
            onClick = {
                homeViewModel.onEvent(HomeEvent.OpenExistingNote(it.note.noteId))
                navigateTo(Destinations.NOTE_ROUTE)
            },
        )
    }
}

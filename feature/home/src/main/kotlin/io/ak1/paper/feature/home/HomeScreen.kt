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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import io.ak1.paper.core.ui.Destinations
import io.ak1.paper.core.ui.NotesListComponent
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.R
import io.ak1.rangvikalp.colorArray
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
    val context = LocalContext.current
    val appName = remember(context) {
        context.packageManager.getApplicationLabel(context.applicationInfo).toString()
    }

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
                        fontFamily = FontFamily(Font(R.font.lavishly_yours_regular)),
                    )
                },
                actions = {
                    PaperIconButton(id = R.drawable.ic_search) {
                        navigateTo(Destinations.SEARCH_ROUTE)
                    }
                    PaperIconButton(id = R.drawable.ic_more) {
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
                    painter = painterResource(id = R.drawable.ic_feather),
                    contentDescription = null,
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
            onClick = {
                homeViewModel.onEvent(HomeEvent.OpenExistingNote(it.note.noteId))
                navigateTo(Destinations.NOTE_ROUTE)
            },
        )
    }
}

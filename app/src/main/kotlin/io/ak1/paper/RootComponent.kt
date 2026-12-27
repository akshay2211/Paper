@file:OptIn(ExperimentalUuidApi::class)

package io.ak1.paper

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalUriHandler
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.ak1.paper.core.designsystem.PaperTheme
import io.ak1.paper.core.ui.LocalDoodleRenderer
import io.ak1.paper.feature.note.doodle.DoodleStrokesView
import io.ak1.paper.domain.model.ImageChooserType
import io.ak1.paper.domain.repository.PreferencesRepository
import io.ak1.paper.domain.repository.THEME_DARK
import io.ak1.paper.domain.repository.THEME_LIGHT
import io.ak1.paper.domain.repository.THEME_SYSTEM
import io.ak1.paper.feature.home.HomeScreen
import io.ak1.paper.feature.note.doodle.DoodleScreen
import io.ak1.paper.feature.note.editor.BLOCK_LAB_NOTE_ID
import io.ak1.paper.feature.note.editor.BlockEditorScreen
import io.ak1.paper.feature.note.workspace.NoteWorkspace
import io.ak1.paper.feature.note.image.ImageScreen
import io.ak1.paper.feature.note.preview.PreviewScreen
import io.ak1.paper.feature.note.versions.VersionHistoryScreen
import io.ak1.paper.feature.search.SearchScreen
import io.ak1.paper.feature.search.ask.AskScreen
import io.ak1.paper.feature.settings.SettingsScreen
import org.koin.compose.koinInject
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@Composable
fun RootComponent(startNoteId: String? = null) {
    val isDark = isSystemInDarkThemeCustom()
    val uriHandler = LocalUriHandler.current
    // The theme preference drives light/dark app-wide; the home and editor
    // sub-themes follow it via LocalPaperDark (card-sheet / readable-ink skins).
    PaperTheme(darkTheme = isDark) {
        Surface(color = MaterialTheme.colorScheme.background) {
          CompositionLocalProvider(
              LocalDoodleRenderer provides { rawText, modifier -> DoodleStrokesView(rawText, modifier) },
          ) {
            val scrollState = rememberLazyListState()
            val navController = rememberNavController()

            // share-intent / launcher-shortcut entry: land on home, open the editor
            LaunchedEffect(startNoteId) {
                if (startNoteId != null) navController.navigate(NoteRoute(startNoteId))
            }

            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                enterTransition = { slideInHorizontally(initialOffsetX = { it / 4 }) + fadeIn() },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it / 4 }) + fadeOut() },
            ) {
                composable<HomeRoute> {
                    HomeScreen(
                        isDark = isDark,
                        scrollState = scrollState,
                        onSearch = { navController.navigate(SearchRoute) },
                        onSettings = { navController.navigate(SettingsRoute) },
                        onNewNote = { folderId ->
                            navController.navigate(NoteRoute(Uuid.random().toString(), folderId))
                        },
                        onOpenNote = { noteId -> navController.navigate(NoteRoute(noteId)) },
                        onAsk = { navController.navigate(AskRoute) },
                    )
                }
                composable<AskRoute> {
                    AskScreen(
                        onOpenNote = { noteId -> navController.navigate(NoteRoute(noteId)) },
                        navigateUp = { navController.navigateUp() },
                    )
                }
                composable<NoteRoute> { entry ->
                    val route = entry.toRoute<NoteRoute>()
                    // Block-based editor is the note editor now; the legacy
                    // NoteScreen remains in the codebase but unrouted. The
                    // workspace adds a page-tree sidebar on wide windows.
                    NoteWorkspace(
                        noteId = route.noteId,
                        folderId = route.folderId,
                        onOpenDoodle = { noteId, doodleId ->
                            navController.navigate(DoodleRoute(noteId, doodleId.orEmpty()))
                        },
                        onOpenImage = { noteId, chooser ->
                            navController.navigate(ImageRoute(noteId, chooser.name))
                        },
                        onOpenPreview = { noteId, index ->
                            navController.navigate(PreviewRoute(noteId, index))
                        },
                        onOpenPageExternal = { childNoteId -> navController.navigate(NoteRoute(childNoteId)) },
                        onOpenHistory = { noteId -> navController.navigate(VersionHistoryRoute(noteId)) },
                        backPress = { navController.navigateUp() },
                    )
                }
                composable<VersionHistoryRoute> { entry ->
                    val route = entry.toRoute<VersionHistoryRoute>()
                    VersionHistoryScreen(
                        noteId = route.noteId,
                        // Restore rewrote the note's rows; relaunch the editor so
                        // its in-memory state can't clobber them on next persist.
                        onRestored = {
                            navController.navigate(NoteRoute(route.noteId)) {
                                popUpTo<NoteRoute> { inclusive = true }
                            }
                        },
                        navigateUp = { navController.navigateUp() },
                    )
                }
                composable<SearchRoute> {
                    SearchScreen(
                        onOpenNote = { noteId -> navController.navigate(NoteRoute(noteId)) },
                        navigateUp = { navController.navigateUp() },
                    )
                }
                composable<SettingsRoute> {
                    SettingsScreen(
                        navigateUp = { navController.navigateUp() },
                        openLab = { navController.navigate(BlockEditorLabRoute) },
                    ) { uriHandler.openUri(it) }
                }
                composable<BlockEditorLabRoute> {
                    BlockEditorScreen(
                        noteId = BLOCK_LAB_NOTE_ID,
                        onOpenDoodle = { doodleId ->
                            navController.navigate(DoodleRoute(BLOCK_LAB_NOTE_ID, doodleId.orEmpty()))
                        },
                        onOpenImage = { chooser ->
                            navController.navigate(ImageRoute(BLOCK_LAB_NOTE_ID, chooser.name))
                        },
                        onOpenPreview = { index ->
                            navController.navigate(PreviewRoute(BLOCK_LAB_NOTE_ID, index))
                        },
                        onOpenPage = { childNoteId -> navController.navigate(NoteRoute(childNoteId)) },
                        onOpenHistory = { noteId -> navController.navigate(VersionHistoryRoute(noteId)) },
                        backPress = { navController.navigateUp() },
                    )
                }
                composable<DoodleRoute> { entry ->
                    val route = entry.toRoute<DoodleRoute>()
                    DoodleScreen(
                        noteId = route.noteId,
                        doodleId = route.doodleId,
                    ) { navController.navigateUp() }
                }
                composable<ImageRoute> { entry ->
                    val route = entry.toRoute<ImageRoute>()
                    ImageScreen(
                        noteId = route.noteId,
                        chooser = ImageChooserType.valueOf(route.chooser),
                    ) { navController.navigateUp() }
                }
                composable<PreviewRoute> { entry ->
                    val route = entry.toRoute<PreviewRoute>()
                    PreviewScreen(
                        noteId = route.noteId,
                        initialIndex = route.index,
                        onEditDoodle = { doodleId ->
                            navController.navigate(DoodleRoute(route.noteId, doodleId))
                        },
                        backPress = { navController.navigateUp() },
                    )
                }
            }
          }
        }
    }
}

@Composable
private fun isSystemInDarkThemeCustom(): Boolean {
    // Async on purpose: a blocking DataStore read here sits on the critical path of
    // the first frame. Worst case is one frame of system theme before the stored
    // choice lands.
    val preferences = koinInject<PreferencesRepository>()
    val theme = preferences.theme.collectAsState(initial = THEME_SYSTEM)
    return when (theme.value) {
        THEME_DARK -> true
        THEME_LIGHT -> false
        else -> isSystemInDarkTheme()
    }
}

@file:OptIn(ExperimentalUuidApi::class)

package io.ak1.paper

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import io.ak1.paper.core.ui.LocalDoodleRenderer
import io.ak1.paper.feature.note.doodle.DoodleStrokesView
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalUriHandler
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.ak1.paper.core.designsystem.PaperTheme
import io.ak1.paper.domain.repository.PreferencesRepository
import io.ak1.paper.domain.repository.THEME_DARK
import io.ak1.paper.domain.repository.THEME_LIGHT
import io.ak1.paper.domain.repository.THEME_SYSTEM
import io.ak1.paper.feature.home.HomeScreen
import io.ak1.paper.feature.note.doodle.DoodleScreen
import io.ak1.paper.feature.note.editor.BLOCK_LAB_NOTE_ID
import io.ak1.paper.feature.note.editor.BlockEditorScreen
import io.ak1.paper.feature.note.workspace.NoteWorkspace
import io.ak1.paper.feature.note.preview.PreviewScreen
import io.ak1.paper.feature.note.versions.VersionHistoryScreen
import io.ak1.paper.feature.search.SearchScreen
import io.ak1.paper.feature.search.ask.AskScreen
import io.ak1.paper.feature.settings.SettingsScreen
import org.koin.compose.koinInject
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Shared root for the non-Android entry points (desktop / iOS / js / wasm).
 * Mirrors the Android RootComponent with the full feature:note flow — notes,
 * doodles and media previews. Camera/gallery capture rows only appear on
 * platforms whose capture seam provides them (Android today), so the image
 * screen has no route here.
 */
@Composable
fun PaperApp() {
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
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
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
                    NoteWorkspace(
                        noteId = route.noteId,
                        folderId = route.folderId,
                        onOpenDoodle = { noteId, doodleId ->
                            navController.navigate(DoodleRoute(noteId, doodleId.orEmpty()))
                        },
                        onOpenImage = { _, _ -> /* no capture seam on these platforms */ },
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
                composable<DoodleRoute> { entry ->
                    val route = entry.toRoute<DoodleRoute>()
                    DoodleScreen(
                        noteId = route.noteId,
                        doodleId = route.doodleId,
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
                        onOpenImage = { /* no capture seam on these platforms */ },
                        onOpenPreview = { index ->
                            navController.navigate(PreviewRoute(BLOCK_LAB_NOTE_ID, index))
                        },
                        onOpenPage = { childNoteId -> navController.navigate(NoteRoute(childNoteId)) },
                        onOpenHistory = { noteId -> navController.navigate(VersionHistoryRoute(noteId)) },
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
    // Async on purpose: a blocking preferences read here sits on the critical path
    // of the first frame. Worst case is one frame of system theme before the
    // stored choice lands.
    val preferences = koinInject<PreferencesRepository>()
    val theme = preferences.theme.collectAsState(initial = THEME_SYSTEM)
    return when (theme.value) {
        THEME_DARK -> true
        THEME_LIGHT -> false
        else -> isSystemInDarkTheme()
    }
}

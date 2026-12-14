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
import io.ak1.paper.feature.note.NoteScreen
import io.ak1.paper.feature.note.doodle.DoodleScreen
import io.ak1.paper.feature.note.editor.BLOCK_LAB_NOTE_ID
import io.ak1.paper.feature.note.editor.BlockEditorScreen
import io.ak1.paper.feature.note.preview.PreviewScreen
import io.ak1.paper.feature.search.SearchScreen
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
    PaperTheme(isDark) {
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
                        onNewNote = { navController.navigate(NoteRoute(Uuid.random().toString())) },
                        onOpenNote = { noteId -> navController.navigate(NoteRoute(noteId)) },
                    )
                }
                composable<NoteRoute> { entry ->
                    val route = entry.toRoute<NoteRoute>()
                    val onOpenDoodle = { doodleId: String? ->
                        navController.navigate(DoodleRoute(route.noteId, doodleId.orEmpty()))
                    }
                    val onOpenPreview = { index: Int ->
                        navController.navigate(PreviewRoute(route.noteId, index))
                    }
                    // Block editor everywhere except web, which falls back to the
                    // legacy single-body editor (the block editor freezes on JS).
                    if (usesBlockEditor) {
                        BlockEditorScreen(
                            noteId = route.noteId,
                            onOpenDoodle = onOpenDoodle,
                            onOpenImage = { /* no capture seam on these platforms */ },
                            onOpenPreview = onOpenPreview,
                            backPress = { navController.navigateUp() },
                        )
                    } else {
                        NoteScreen(
                            noteId = route.noteId,
                            onOpenDoodle = onOpenDoodle,
                            onOpenImage = { /* no capture seam on these platforms */ },
                            onOpenPreview = onOpenPreview,
                            backPress = { navController.navigateUp() },
                        )
                    }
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
                        // The Labs block-editor playground is hidden where the
                        // block editor isn't used (web).
                        openLab = if (usesBlockEditor) {
                            { navController.navigate(BlockEditorLabRoute) }
                        } else {
                            null
                        },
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

@file:OptIn(ExperimentalUuidApi::class)

package io.ak1.paper

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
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
import io.ak1.paper.feature.search.SearchScreen
import io.ak1.paper.feature.settings.SettingsScreen
import io.ak1.paper.note.NoteEditorScreen
import org.koin.compose.koinInject
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Shared root for the non-Android entry points (desktop / iOS / js / wasm).
 * Mirrors the Android RootComponent, except notes open in the shared
 * text-only editor: doodles, camera and image attachments are still
 * Android-only (feature:note).
 */
@Composable
fun PaperApp() {
    val isDark = isSystemInDarkThemeCustom()
    val uriHandler = LocalUriHandler.current
    PaperTheme(isDark) {
        Surface(color = MaterialTheme.colorScheme.background) {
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
                    NoteEditorScreen(
                        noteId = route.noteId,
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
                    SettingsScreen({ navController.navigateUp() }) { uriHandler.openUri(it) }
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

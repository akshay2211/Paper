package io.ak1.paper

import android.content.res.Configuration
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.navigation.ModalBottomSheetLayout
import androidx.compose.material.navigation.bottomSheet
import androidx.compose.material.navigation.rememberBottomSheetNavigator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.ak1.paper.core.designsystem.PaperTheme
import io.ak1.paper.core.ui.Destinations
import io.ak1.paper.data.preferences.isDarkThemeOn
import io.ak1.paper.data.preferences.themePreferenceKey
import io.ak1.paper.data.preferences.dataStore
import io.ak1.paper.feature.home.HomeScreen
import io.ak1.paper.feature.note.NoteScreen
import io.ak1.paper.feature.note.doodle.DoodleScreen
import io.ak1.paper.feature.note.image.ImageScreen
import io.ak1.paper.feature.note.options.OptionsScreen
import io.ak1.paper.feature.note.preview.PreviewScreen
import io.ak1.paper.feature.search.SearchScreen
import io.ak1.paper.feature.settings.SettingsScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

@Composable
fun RootComponent() {
    val isDark = isSystemInDarkThemeCustom()
    val uriHandler = LocalUriHandler.current
    PaperTheme(isDark) {
        Surface(color = MaterialTheme.colorScheme.background) {
            val scrollState = rememberLazyListState()
            val bottomSheetNavigator = rememberBottomSheetNavigator()
            val navController = rememberNavController(bottomSheetNavigator)
            ModalBottomSheetLayout(bottomSheetNavigator) {
                NavHost(
                    navController = navController,
                    startDestination = Destinations.HOME_ROUTE,
                ) {
                    composable(Destinations.HOME_ROUTE) {
                        HomeScreen(isDark, scrollState) { navController.navigate(it) }
                    }
                    composable(Destinations.NOTE_ROUTE) {
                        NoteScreen({ navController.navigate(it) }) { navController.navigateUp() }
                    }
                    composable(Destinations.SEARCH_ROUTE) { SearchScreen(navController) }
                    composable(Destinations.SETTING_ROUTE) {
                        SettingsScreen({ navController.navigateUp() }) { uriHandler.openUri(it) }
                    }
                    composable(Destinations.DOODLE_ROUTE) {
                        DoodleScreen { navController.navigateUp() }
                    }
                    composable(Destinations.IMAGE_ROUTE) {
                        ImageScreen { navController.navigateUp() }
                    }
                    composable(Destinations.PREVIEW_ROUTE) {
                        PreviewScreen({ navController.navigate(it) }) { navController.navigateUp() }
                    }
                    bottomSheet(Destinations.OPTIONS_ROUTE) {
                        OptionsScreen({ navController.navigate(it) }) { navController.navigateUp() }
                    }
                }
            }
        }
    }
}

@Composable
private fun isSystemInDarkThemeCustom(): Boolean {
    val context = LocalContext.current
    val initial = runBlocking { context.dataStore.data.first() }
    val theme = context.isDarkThemeOn().collectAsState(initial = initial[themePreferenceKey] ?: 0)
    return when (theme.value) {
        2 -> true
        1 -> false
        else -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }
}

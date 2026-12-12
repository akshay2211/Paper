@file:OptIn(ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.custom_theme
import io.ak1.paper.core.ui.generated.resources.dark_mode_selected
import io.ak1.paper.core.ui.generated.resources.default_theme
import io.ak1.paper.core.ui.generated.resources.ic_back
import io.ak1.paper.core.ui.generated.resources.ic_github
import io.ak1.paper.core.ui.generated.resources.ic_issue
import io.ak1.paper.core.ui.generated.resources.ic_star
import io.ak1.paper.core.ui.generated.resources.light_mode_selected
import io.ak1.paper.core.ui.generated.resources.settings_title
import io.ak1.paper.domain.repository.PreferencesRepository
import io.ak1.paper.domain.repository.THEME_DARK
import io.ak1.paper.domain.repository.THEME_LIGHT
import io.ak1.paper.domain.repository.THEME_SYSTEM
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.getKoin
import org.koin.compose.koinInject

@Composable
fun SettingsScreen(
    navigateUp: () -> Unit,
    // Lab prototype entry (block editor); hosts that don't wire it get no row.
    openLab: (() -> Unit)? = null,
    openWith: (String) -> Unit,
) {
    Scaffold(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(Res.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(0.dp, 9.dp),
                    )
                },
                navigationIcon = {
                    PaperIconButton(icon = Res.drawable.ic_back, contentDescription = "Back") { navigateUp() }
                },
            )
        },
    ) { padding ->
        val preferences = koinInject<PreferencesRepository>()
        val theme = preferences.theme.collectAsState(initial = THEME_SYSTEM)
        val coroutineScope = rememberCoroutineScope()
        val elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            hoveredElevation = 0.dp,
            focusedElevation = 0.dp,
        )
        Column(
            Modifier
                .padding(padding)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .width(600.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f, true)) {
                        Text(
                            "Theme",
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 2,
                            textAlign = TextAlign.Start,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            stringResource(
                                if (theme.value == THEME_SYSTEM) Res.string.default_theme else Res.string.custom_theme,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Start,
                        )
                    }
                    Switch(
                        modifier = Modifier.testTag("switch_theme"),
                        colors = SwitchDefaults.colors(uncheckedThumbColor = MaterialTheme.colorScheme.secondary),
                        onCheckedChange = { checked ->
                            coroutineScope.launch {
                                preferences.setTheme(if (checked) THEME_LIGHT else THEME_SYSTEM)
                            }
                        },
                        checked = theme.value != THEME_SYSTEM,
                    )
                }
                if (theme.value != THEME_SYSTEM) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f, true)) {
                            Text(
                                "Dark Mode",
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 2,
                                textAlign = TextAlign.Start,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(
                                    when (theme.value) {
                                        THEME_LIGHT -> Res.string.light_mode_selected
                                        THEME_DARK -> Res.string.dark_mode_selected
                                        else -> Res.string.default_theme
                                    },
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Start,
                            )
                        }
                        Switch(
                            modifier = Modifier.testTag("switch_dark_mode"),
                            colors = SwitchDefaults.colors(uncheckedThumbColor = MaterialTheme.colorScheme.secondary),
                            onCheckedChange = { checked ->
                                coroutineScope.launch {
                                    preferences.setTheme(if (checked) THEME_DARK else THEME_LIGHT)
                                }
                            },
                            checked = theme.value == THEME_DARK,
                        )
                    }
                }

                // Sections contributed by optional modules (none in the
                // open-source configuration).
                val koin = getKoin()
                val extensions = remember(koin) {
                    koin.getAll<SettingsExtension>().sortedBy { it.order }
                }
                extensions.forEach { it.Section() }

                if (openLab != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = openLab)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f, true)) {
                            Text(
                                "Labs",
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 2,
                                textAlign = TextAlign.Start,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "Block editor playground note",
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }

                Column(
                    Modifier.weight(1f, true),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Row {
                        LinkButton(Res.drawable.ic_github, MaterialTheme.colorScheme.surface, "Get Source", elevation) {
                            openWith("https://github.com/akshay2211/Paper")
                        }
                        LinkButton(Res.drawable.ic_star, Color(0xFFF44336), "Spare a Star", elevation) {
                            openWith("https://github.com/akshay2211/Paper")
                        }
                        LinkButton(Res.drawable.ic_issue, Color(0xFFFBC02D), "File a Bug", elevation) {
                            openWith("https://github.com/akshay2211/Paper/issues")
                        }
                    }
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .navigationBarsPadding(),
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.LinkButton(
    icon: DrawableResource,
    tint: Color,
    label: String,
    elevation: ButtonElevation,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        elevation = elevation,
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        modifier = Modifier.weight(1f, true),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painterResource(icon),
                contentDescription = label,
                tint = tint,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.onSurface, CircleShape)
                    .padding(10.dp),
            )
            Spacer(modifier = Modifier
                .fillMaxWidth()
                .height(5.dp))
            Text(
                text = label,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

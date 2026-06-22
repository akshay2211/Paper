@file:OptIn(ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.settings

import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.R
import io.ak1.paper.data.preferences.dataStore
import io.ak1.paper.data.preferences.isDarkThemeOn
import io.ak1.paper.data.preferences.themePreferenceKey
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(navigateUp: () -> Unit, openWith: (String) -> Unit) {
    Scaffold(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(id = R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(0.dp, 9.dp),
                    )
                },
                navigationIcon = {
                    PaperIconButton(id = R.drawable.ic_back) { navigateUp() }
                },
            )
        },
    ) { padding ->
        val context = LocalContext.current
        val theme = context.isDarkThemeOn().collectAsState(initial = 0)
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
                                id = if (theme.value == 0) R.string.default_theme else R.string.custom_theme,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Start,
                        )
                    }
                    Switch(
                        colors = SwitchDefaults.colors(uncheckedThumbColor = MaterialTheme.colorScheme.secondary),
                        onCheckedChange = { checked ->
                            coroutineScope.launch {
                                context.dataStore.edit { it[themePreferenceKey] = if (checked) 1 else 0 }
                            }
                        },
                        checked = theme.value != 0,
                    )
                }
                if (theme.value != 0) {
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
                                    id = when (theme.value) {
                                        1 -> R.string.light_mode_selected
                                        2 -> R.string.dark_mode_selected
                                        else -> R.string.default_theme
                                    },
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Start,
                            )
                        }
                        Switch(
                            colors = SwitchDefaults.colors(uncheckedThumbColor = MaterialTheme.colorScheme.secondary),
                            onCheckedChange = { checked ->
                                coroutineScope.launch {
                                    context.dataStore.edit { it[themePreferenceKey] = if (checked) 2 else 1 }
                                }
                            },
                            checked = theme.value == 2,
                        )
                    }
                }

                Column(
                    Modifier.weight(1f, true),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Row {
                        LinkButton(R.drawable.ic_github, MaterialTheme.colorScheme.surface, "Get Source", elevation) {
                            openWith("https://github.com/akshay2211/Paper")
                        }
                        LinkButton(R.drawable.ic_star, Color(0xFFF44336), "Spare a Star", elevation) {
                            openWith("https://github.com/akshay2211/Paper")
                        }
                        LinkButton(R.drawable.ic_issue, Color(0xFFFBC02D), "File a Bug", elevation) {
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
    iconRes: Int,
    tint: Color,
    label: String,
    elevation: androidx.compose.material3.ButtonElevation,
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
                painterResource(id = iconRes),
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

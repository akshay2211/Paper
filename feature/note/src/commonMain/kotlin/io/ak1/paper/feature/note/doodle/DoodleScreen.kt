@file:OptIn(ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.note.doodle

import androidx.compose.animation.Animatable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.ak1.drawbox.DrawBox
import io.ak1.drawbox.domain.model.DrawingSerializer
import io.ak1.drawbox.domain.model.Event
import io.ak1.drawbox.domain.model.PayLoad
import io.ak1.drawbox.presentation.viewmodel.DrawBoxController
import io.ak1.drawbox.presentation.viewmodel.rememberDrawBoxController
import io.ak1.paper.core.ui.CustomAlertDialog
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.deletion_confirmation_doodle
import io.ak1.paper.core.ui.generated.resources.doodle_removed
import io.ak1.paper.core.ui.generated.resources.ic_back
import io.ak1.paper.core.ui.generated.resources.ic_check
import io.ak1.paper.core.ui.generated.resources.ic_color
import io.ak1.paper.core.ui.generated.resources.ic_redo
import io.ak1.paper.core.ui.generated.resources.ic_text
import io.ak1.paper.core.ui.generated.resources.ic_trash
import io.ak1.paper.core.ui.generated.resources.ic_undo
import io.ak1.paper.domain.model.Doodle
import io.ak1.paper.feature.note.platform.PlatformBackHandler
import io.ak1.paper.feature.note.platform.rememberDrawingImageSaver
import io.ak1.paper.feature.note.platform.rememberShowMessage
import io.ak1.rangvikalp.HexRow
import io.ak1.rangvikalp.PresetSwatches
import io.ak1.rangvikalp.RangVikalpColors
import io.ak1.rangvikalp.RangVikalpState
import io.ak1.rangvikalp.colorArray
import io.ak1.rangvikalp.defaultRangVikalpColors
import io.ak1.rangvikalp.rememberRangVikalpState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun DoodleScreen(noteId: String, doodleId: String, backPress: () -> Unit) {
    val doodleViewModel = koinViewModel<DoodleViewModel>(parameters = { parametersOf(noteId, doodleId) })
    val uiState by doodleViewModel.uiState.collectAsState()
    val defaultColor = MaterialTheme.colorScheme.surface
    val controller = rememberDrawBoxController()
    val (showDialog, setShowDialog) = remember { mutableStateOf(false) }
    val saveImage = rememberDrawingImageSaver()
    val showMessage = rememberShowMessage()

    LaunchedEffect(uiState.doodle.doodleId) {
        if (uiState.loading) return@LaunchedEffect
        if (uiState.doodle.rawText.isNotEmpty()) {
            // Historical rawText may be in the drawbox 1.x Gson format; decode
            // through the migration path and feed the 2.x serializer's JSON in.
            val payload = decodeDoodlePayload(uiState.doodle.rawText, defaultColor)
            controller.importPath(DrawingSerializer.serialize(payload))
        } else {
            controller.setBgColor(defaultColor)
        }
    }

    // Saving is event-driven in drawbox 2.x: saveBitmap() renders the canvas
    // and comes back as PngSaved; rawText is serialized from the same state.
    LaunchedEffect(controller) {
        controller.events.collect { event ->
            if (event is Event.PngSaved) {
                val state = controller.state.value
                val json = DrawingSerializer.serialize(PayLoad(state.bgColor, state.elements))
                val uri = event.bitmap?.let { saveImage(it, uiState.doodle.doodleId) }
                doodleViewModel.onEvent(
                    DoodleEvent.Save(
                        uiState.doodle.copy(rawText = json, uri = uri.orEmpty()),
                    ),
                )
                backPress()
            }
        }
    }

    DoodleScreenContent(
        doodle = uiState.doodle,
        controller = controller,
        delete = { setShowDialog(true) },
        backPress = backPress,
    )

    val doodleRemovedMessage = stringResource(Res.string.doodle_removed)
    CustomAlertDialog(
        title = Res.string.deletion_confirmation_doodle,
        showDialog = showDialog,
        setShowDialog = setShowDialog,
    ) {
        doodleViewModel.onEvent(DoodleEvent.Delete(uiState.doodle))
        backPress()
        showMessage(doodleRemovedMessage)
    }
}

@Composable
private fun DoodleScreenContent(
    doodle: Doodle,
    controller: DrawBoxController,
    delete: () -> Unit,
    backPress: () -> Unit,
) {
    val state by controller.state.collectAsState()
    val canUndo by controller.canUndo.collectAsState()
    val canRedo by controller.canRedo.collectAsState()
    val defaultTextColor = remember { Animatable(Color.Black) }
    val defaultBgColor = remember { Animatable(Color.White) }
    var colorIsBg by remember { mutableStateOf(false) }
    var colorBarVisibility by remember { mutableStateOf(false) }
    val coroutine = rememberCoroutineScope()

    fun saveOrExit() {
        if (state.elements.isEmpty()) {
            backPress()
            return
        }
        if (colorBarVisibility) {
            // Let the color bar's exit animation finish before the canvas is
            // rendered to a bitmap (parity with the 1.x behavior).
            colorBarVisibility = false
            coroutine.launch {
                delay(500L)
                controller.saveBitmap()
            }
        } else {
            controller.saveBitmap()
        }
    }

    LaunchedEffect(controller) {
        defaultBgColor.snapTo(controller.state.value.bgColor)
        defaultTextColor.snapTo(controller.state.value.strokeColor)
    }
    // Keep the local animatables in sync when a stored drawing loads in.
    LaunchedEffect(state.bgColor) { defaultBgColor.snapTo(state.bgColor) }

    Scaffold(
        containerColor = defaultBgColor.value,
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                title = { Text(text = "Doodle", color = MaterialTheme.colorScheme.primary) },
                navigationIcon = { PaperIconButton(icon = Res.drawable.ic_back, contentDescription = "Back", onClick = backPress) },
                actions = {
                    PaperIconButton(icon = Res.drawable.ic_check, contentDescription = "Save doodle") {
                        saveOrExit()
                    }
                    PaperIconButton(icon = Res.drawable.ic_trash, contentDescription = "Delete doodle") {
                        if (doodle.rawText.isNotBlank()) delete() else backPress()
                    }
                },
            )
        },
        bottomBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.surface.copy(0.1f))) {
                BottomAppBar(
                    containerColor = Color.Transparent,
                    tonalElevation = 0.dp,
                ) {
                    PaperIconButton(icon = Res.drawable.ic_undo, contentDescription = "Undo", enabled = canUndo) { controller.undo() }
                    PaperIconButton(icon = Res.drawable.ic_redo, contentDescription = "Redo", enabled = canRedo) { controller.redo() }
                    Spacer(modifier = Modifier.weight(1f, fill = true))
                    PaperIconButton(
                        icon = Res.drawable.ic_color,
                        contentDescription = "Background color",
                        tint = defaultBgColor.value,
                        border = defaultBgColor.value == state.bgColor,
                    ) {
                        colorBarVisibility = when {
                            !colorBarVisibility -> true
                            !colorIsBg -> true
                            else -> false
                        }
                        colorIsBg = true
                    }
                    PaperIconButton(icon = Res.drawable.ic_text, contentDescription = "Stroke color", tint = defaultTextColor.value) {
                        colorBarVisibility = when {
                            !colorBarVisibility -> true
                            colorIsBg -> true
                            else -> false
                        }
                        colorIsBg = false
                    }
                }

                val colorState = rememberRangVikalpState()
                AnimatedVisibility(colorBarVisibility) {
                    PresetView(
                        state = colorState,
                        presetGroups = colorArray,
                        colors = defaultRangVikalpColors(),
                        modifier = Modifier.fillMaxHeight(),
                    )
                }

                LaunchedEffect(colorState) {
                    snapshotFlow { colorState.color }
                        .distinctUntilChanged()
                        .collect {
                            coroutine.launch {
                                if (colorIsBg) {
                                    defaultBgColor.animateTo(it, animationSpec = tween(1000)) {
                                        controller.setBgColor(this.value)
                                    }
                                } else {
                                    defaultTextColor.animateTo(it, animationSpec = tween(1000)) {
                                        controller.setColor(this.value)
                                    }
                                }
                                colorBarVisibility = false
                            }
                        }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            DrawBox(
                state = state,
                onIntent = { intent ->
                    colorBarVisibility = false
                    controller.onIntent(intent)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    PlatformBackHandler(enabled = true) {
        saveOrExit()
    }
}

@Composable
private fun PresetView(
    state: RangVikalpState,
    presetGroups: List<List<Color>>,
    colors: RangVikalpColors,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        PresetSwatches(state = state, families = presetGroups, colors = colors)
        Spacer(Modifier.weight(1f, fill = true).heightIn(min = 14.dp))
        HexRow(state = state, colors = colors)
    }
}
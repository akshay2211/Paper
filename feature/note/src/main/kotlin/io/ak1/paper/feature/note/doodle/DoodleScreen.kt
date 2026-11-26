@file:OptIn(ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.note.doodle

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.gson.GsonBuilder
import com.google.gson.JsonSyntaxException
import com.google.gson.reflect.TypeToken
import io.ak1.drawbox.DrawBox
import io.ak1.drawbox.DrawBoxPayLoad
import io.ak1.drawbox.DrawController
import io.ak1.drawbox.PathWrapper
import io.ak1.drawbox.rememberDrawController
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
import io.ak1.paper.feature.note.util.getEncodedString
import io.ak1.paper.feature.note.util.saveImage
import io.ak1.rangvikalp.HexRow
import io.ak1.rangvikalp.PresetSwatches
import io.ak1.rangvikalp.RangVikalpColors
import io.ak1.rangvikalp.RangVikalpState
import io.ak1.rangvikalp.colorArray
import io.ak1.rangvikalp.defaultRangVikalpColors
import io.ak1.rangvikalp.rememberRangVikalpState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val gsonBuilder = GsonBuilder().create()

@Composable
fun DoodleScreen(noteId: String, doodleId: String, backPress: () -> Unit) {
    val doodleViewModel = koinViewModel<DoodleViewModel>(parameters = { parametersOf(noteId, doodleId) })
    val uiState by doodleViewModel.uiState.collectAsState()
    val defaultColor = MaterialTheme.colorScheme.surface
    val drawController = rememberDrawController()
    val (showDialog, setShowDialog) = remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(uiState.doodle.doodleId) {
        drawController.changeBgColor(defaultColor)
        if (uiState.doodle.rawText.isNotEmpty()) {
            val payload = try {
                gsonBuilder.fromJson(uiState.doodle.rawText, DrawBoxPayLoad::class.java)
            } catch (_: JsonSyntaxException) {
                val listType = object : TypeToken<ArrayList<PathWrapper>>() {}.type
                DrawBoxPayLoad(defaultColor, gsonBuilder.fromJson(uiState.doodle.rawText, listType))
            }
            drawController.importPath(payload)
        }
    }

    DoodleScreenContent(
        doodle = uiState.doodle,
        drawController = drawController,
        save = { base64, json, uri ->
            val newDoodle = uiState.doodle.copy(
                base64Text = base64,
                rawText = json,
                uri = uri?.toString().orEmpty(),
            )
            doodleViewModel.onEvent(DoodleEvent.Save(newDoodle))
            backPress()
        },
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
        Toast.makeText(context, doodleRemovedMessage, Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun DoodleScreenContent(
    doodle: Doodle,
    drawController: DrawController,
    save: (base64: String, json: String, uri: android.net.Uri?) -> Unit,
    delete: () -> Unit,
    backPress: () -> Unit,
) {
    val undoCount = remember { mutableStateOf(0) }
    val redoCount = remember { mutableStateOf(0) }
    val defaultTextColor = remember { Animatable(drawController.color) }
    val defaultBgColor = remember { Animatable(drawController.bgColor) }
    var colorIsBg by remember { mutableStateOf(false) }
    var colorBarVisibility by remember { mutableStateOf(false) }
    val coroutine = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(drawController) {
        defaultBgColor.snapTo(drawController.bgColor)
        defaultTextColor.snapTo(drawController.color)
    }

    Scaffold(
        containerColor = defaultBgColor.value,
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                title = { Text(text = "Doodle", color = MaterialTheme.colorScheme.primary) },
                navigationIcon = { PaperIconButton(icon = Res.drawable.ic_back, contentDescription = "Back", onClick = backPress) },
                actions = {
                    PaperIconButton(icon = Res.drawable.ic_check, contentDescription = "Save doodle") {
                        if (drawController.exportPath().path.isNotEmpty()) {
                            if (colorBarVisibility) {
                                colorBarVisibility = false
                                Handler(Looper.getMainLooper()).postDelayed(
                                    { drawController.saveBitmap() }, 500L,
                                )
                                return@PaperIconButton
                            }
                            drawController.saveBitmap()
                        } else backPress()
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
                    PaperIconButton(icon = Res.drawable.ic_undo, contentDescription = "Undo", enabled = undoCount.value != 0) { drawController.unDo() }
                    PaperIconButton(icon = Res.drawable.ic_redo, contentDescription = "Redo", enabled = redoCount.value != 0) { drawController.reDo() }
                    Spacer(modifier = Modifier.weight(1f, fill = true))
                    PaperIconButton(
                        icon = Res.drawable.ic_color,
                        contentDescription = "Background color",
                        tint = defaultBgColor.value,
                        border = defaultBgColor.value == drawController.bgColor,
                    ) {
                        colorBarVisibility = when {
                            !colorBarVisibility -> true
                            !colorIsBg -> true
                            else -> false
                        }
                        colorIsBg = true
                        drawController.changeBgColor(defaultBgColor.value)
                    }
                    PaperIconButton(icon = Res.drawable.ic_text, contentDescription = "Stroke color", tint = defaultTextColor.value) {
                        colorBarVisibility = when {
                            !colorBarVisibility -> true
                            colorIsBg -> true
                            else -> false
                        }
                        colorIsBg = false
                        drawController.changeColor(defaultTextColor.value)
                    }
                }

                val state = rememberRangVikalpState()
                AnimatedVisibility(colorBarVisibility) {
                    PresetView(
                        state = state,
                        presetGroups = colorArray,
                        colors = defaultRangVikalpColors(),
                        modifier = Modifier.fillMaxHeight(),
                    )
                }

                LaunchedEffect(state) {
                    snapshotFlow { state.color }
                        .distinctUntilChanged()
                        .collect {
                            coroutine.launch {
                                if (colorIsBg) {
                                    defaultBgColor.animateTo(it, animationSpec = tween(1000)) {
                                        drawController.changeBgColor(this.value)
                                    }
                                } else {
                                    defaultTextColor.animateTo(it, animationSpec = tween(1000)) {
                                        drawController.changeColor(this.value)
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
                drawController = drawController,
                modifier = Modifier.fillMaxSize(),
                backgroundColor = defaultBgColor.value,
                bitmapCallback = { bitmap, _ ->
                    val base64 = bitmap?.asAndroidBitmap()?.getEncodedString().orEmpty()
                    val uri = context.saveImage(bitmap?.asAndroidBitmap(), doodle.doodleId)
                    val list = drawController.exportPath()
                    val json = gsonBuilder.toJson(list)
                    save(base64, json, uri)
                },
            ) { undo, redo ->
                colorBarVisibility = false
                undoCount.value = undo
                redoCount.value = redo
            }
        }
    }

    BackHandler(enabled = true) {
        if (drawController.exportPath().path.isNotEmpty()) drawController.saveBitmap()
        else backPress()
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

package io.ak1.paper.feature.note.editor

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import io.ak1.drawbox.DrawBox
import io.ak1.drawbox.domain.model.DrawingSerializer
import io.ak1.drawbox.presentation.viewmodel.rememberDrawBoxController
import io.ak1.paper.feature.note.doodle.decodeDoodlePayload

/**
 * Read-only stroke rendering for a doodle block whose PNG hasn't been
 * rendered on this device yet (rows sync instantly; the rendered file is a
 * local artifact). Intents are dropped — the canvas just displays — and a
 * transparent overlay owns the tap so the block opens the real editor
 * instead of starting a stroke.
 */
@Composable
internal fun InlineDoodlePreview(
    rawText: String,
    fallbackBgColor: Color,
    onOpen: () -> Unit,
) {
    val controller = rememberDrawBoxController()
    val state by controller.state.collectAsState()

    LaunchedEffect(rawText) {
        val payload = decodeDoodlePayload(rawText, fallbackBgColor)
        controller.importPath(DrawingSerializer.serialize(payload))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        DrawBox(
            state = state,
            onIntent = { /* read-only: display, never mutate */ },
            modifier = Modifier.fillMaxSize(),
            showGrid = false,
        )
        // On top of the canvas: swallow gestures, forward taps as "open".
        Box(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(Unit) { detectTapGestures { onOpen() } },
        )
    }
}

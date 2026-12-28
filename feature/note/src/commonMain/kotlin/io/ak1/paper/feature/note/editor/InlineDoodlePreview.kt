package io.ak1.paper.feature.note.editor

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import io.ak1.paper.feature.note.doodle.DoodleStrokesView

/**
 * A doodle block's inline render: the strokes drawn read-only, with a
 * transparent overlay that owns the tap so the block opens the editor instead
 * of starting a stroke.
 */
@Composable
internal fun InlineDoodlePreview(
    rawText: String,
    fallbackBgColor: Color,
    onOpen: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        DoodleStrokesView(rawText = rawText, modifier = Modifier.fillMaxSize(), bgColor = fallbackBgColor)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { onOpen() } },
        )
    }
}

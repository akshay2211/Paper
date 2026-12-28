package io.ak1.paper.feature.home.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Faint dot-grid texture drawn behind content (true-black background look). Dots
 * are laid out on a fixed pitch; nothing is allocated per frame beyond the draw
 * ops, and the px conversions are cached by [drawWithCache].
 */
fun Modifier.dotGrid(
    color: Color,
    radius: Dp = HomeTokens.DotRadius,
    pitch: Dp = HomeTokens.DotPitch,
): Modifier = drawWithCache {
    val r = radius.toPx()
    val p = pitch.toPx().coerceAtLeast(1f)
    onDrawBehind {
        var y = p / 2f
        while (y < size.height) {
            var x = p / 2f
            while (x < size.width) {
                drawCircle(color = color, radius = r, center = Offset(x, y))
                x += p
            }
            y += p
        }
    }
}

/**
 * Low-alpha horizontal wave lines, used under the cut-out image on image cards.
 * The [Path] is remembered across draws and only re-traced when the size changes.
 */
fun Modifier.wavyPattern(
    color: Color,
    amplitude: Dp = 6.dp,
    wavelength: Dp = 54.dp,
    rowGap: Dp = 20.dp,
    stroke: Dp = 2.dp,
): Modifier = drawWithCache {
    val amp = amplitude.toPx()
    val wl = wavelength.toPx().coerceAtLeast(1f)
    val gap = rowGap.toPx().coerceAtLeast(1f)
    val strokePx = stroke.toPx()
    val step = wl / 12f
    val path = Path()
    // Trace once for this size; drawWithCache re-invokes this block on resize.
    var y = gap
    while (y < size.height) {
        path.moveTo(0f, y)
        var x = 0f
        while (x <= size.width) {
            path.lineTo(x, y + amp * sin(x / wl * 2f * PI).toFloat())
            x += step
        }
        y += gap
    }
    onDrawBehind {
        drawPath(path = path, color = color, style = Stroke(width = strokePx))
    }
}

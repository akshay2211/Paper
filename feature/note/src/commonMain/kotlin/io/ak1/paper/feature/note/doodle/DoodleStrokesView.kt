package io.ak1.paper.feature.note.doodle

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import io.ak1.drawbox.domain.model.Element
import io.ak1.drawbox.domain.model.bounds
import kotlin.math.max
import kotlin.math.min

/**
 * Read-only render of a doodle from its stroke data ([rawText]) — doodles are
 * vector, drawn live wherever they appear instead of being flattened to a PNG.
 *
 * Deliberately a plain [Canvas], NOT the interactive DrawBox composable:
 * DrawBox's gesture handlers consume drags unconditionally, which would swallow
 * the scroll of any list/pager this sits inside. A Canvas consumes no pointer
 * events, so the containing list scrolls and a tap still reaches the card.
 * Paper's doodles are freehand [Element.Path] strokes, so this renders them at
 * full fidelity; other element kinds (none created in Paper) are skipped.
 *
 * The drawing is framed to fill the view: the strokes' bounding box is scaled
 * and centered into the available space.
 */
@Composable
fun DoodleStrokesView(
    rawText: String,
    modifier: Modifier = Modifier,
    bgColor: Color = MaterialTheme.colorScheme.surface,
) {
    val payload = remember(rawText, bgColor) { decodeDoodlePayload(rawText, bgColor) }
    val elements = payload.elements

    Canvas(modifier = modifier.clipToBounds()) {
        drawRect(color = payload.bgColor)

        val fit = fitTransform(elements, size.width, size.height) ?: return@Canvas
        fun project(p: Offset) = Offset(p.x * fit.scale + fit.dx, p.y * fit.scale + fit.dy)

        elements.forEach { element ->
            if (element !is Element.Path) return@forEach
            val color = element.strokeColor.copy(alpha = element.alpha)
            val width = (element.strokeWidth * fit.scale).coerceAtLeast(1f)
            val pts = element.samples
            when {
                pts.isEmpty() -> Unit
                pts.size == 1 -> drawCircle(color, radius = width / 2f, center = project(pts[0].position))
                else -> {
                    val path = Path()
                    pts.forEachIndexed { i, s ->
                        val sp = project(s.position)
                        if (i == 0) path.moveTo(sp.x, sp.y) else path.lineTo(sp.x, sp.y)
                    }
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
    }
}

/** scale + translation that fits the elements' bounding box, centered, into [w]×[h]. */
private class FitTransform(val scale: Float, val dx: Float, val dy: Float)

private fun fitTransform(elements: List<Element>, w: Float, h: Float, margin: Float = 0.86f): FitTransform? {
    if (elements.isEmpty() || w <= 0f || h <= 0f) return null

    var left = Float.MAX_VALUE
    var top = Float.MAX_VALUE
    var right = -Float.MAX_VALUE
    var bottom = -Float.MAX_VALUE
    var any = false
    elements.forEach { element ->
        val b = element.bounds()
        any = true
        left = min(left, b.left)
        top = min(top, b.top)
        right = max(right, b.right)
        bottom = max(bottom, b.bottom)
    }
    if (!any) return null

    val contentW = (right - left).coerceAtLeast(1f)
    val contentH = (bottom - top).coerceAtLeast(1f)
    // Allow well below 1 so a large canvas shrinks to fit; cap so a dot isn't blown up.
    val scale = (min(w / contentW, h / contentH) * margin).coerceIn(0.02f, 4f)
    val centerX = (left + right) / 2f
    val centerY = (top + bottom) / 2f
    return FitTransform(scale, w / 2f - centerX * scale, h / 2f - centerY * scale)
}

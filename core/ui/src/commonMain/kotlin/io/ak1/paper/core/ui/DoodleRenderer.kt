package io.ak1.paper.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * Renders a doodle's strokes ([rawText]) read-only. Doodles have no PNG — they
 * are drawn live from their vector data wherever they appear.
 *
 * Provided by the app layer (which depends on the drawing SDK) and consumed
 * here in core:ui, which must not depend on it directly. Null by default, so
 * builds without a renderer (and the open-source configuration) simply show
 * the media placeholder instead.
 */
typealias DoodleRenderer = @Composable (rawText: String, modifier: Modifier) -> Unit

val LocalDoodleRenderer = staticCompositionLocalOf<DoodleRenderer?> { null }

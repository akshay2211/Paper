package io.ak1.paper.feature.note.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import io.ak1.paper.domain.model.ImageChooserType

/**
 * Hardware back/gesture interception. Non-Android platforms are a no-op: every
 * screen has explicit back affordances, and window close/navigation is handled
 * by the host there.
 */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/** Transient user-facing confirmation (Toast on Android, no-op elsewhere). */
@Composable
expect fun rememberShowMessage(): (String) -> Unit

/**
 * Persists a rendered drawing/photo and returns a URI string that Coil can
 * display on this platform (content:// on Android, file:// on desktop/iOS,
 * data: on web), or null when storage is unavailable.
 */
@Composable
expect fun rememberDrawingImageSaver(): (bitmap: ImageBitmap, name: String) -> String?

/**
 * Entry points into platform image capture for the options sheet. A null
 * action means that capability doesn't exist on this platform and its row is
 * hidden. [takePhoto] owns the camera permission flow and only calls through
 * once capture may proceed.
 */
class MediaCaptureActions(
    val takePhoto: (() -> Unit)?,
    val pickImage: (() -> Unit)?,
)

@Composable
expect fun rememberMediaCaptureActions(onAddImage: (ImageChooserType) -> Unit): MediaCaptureActions
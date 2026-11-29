package io.ak1.paper.feature.note.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import io.ak1.paper.domain.model.ImageChooserType
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

@Composable
actual fun rememberShowMessage(): (String) -> Unit = remember { {} }

@OptIn(ExperimentalEncodingApi::class)
@Composable
actual fun rememberDrawingImageSaver(): (bitmap: ImageBitmap, name: String) -> String? =
    remember {
        saver@{ bitmap, _ ->
            // No file system on web: previews render from an inline data URI.
            val bytes = Image.makeFromBitmap(bitmap.asSkiaBitmap())
                .encodeToData(EncodedImageFormat.PNG)?.bytes ?: return@saver null
            "data:image/png;base64," + Base64.encode(bytes)
        }
    }

@Composable
actual fun rememberMediaCaptureActions(onAddImage: (ImageChooserType) -> Unit): MediaCaptureActions =
    MediaCaptureActions(takePhoto = null, pickImage = null)
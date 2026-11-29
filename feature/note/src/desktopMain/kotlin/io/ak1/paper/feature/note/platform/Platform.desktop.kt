package io.ak1.paper.feature.note.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import io.ak1.paper.domain.model.ImageChooserType
import java.io.File
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

private fun ImageBitmap.encodeToPng(): ByteArray? =
    Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

@Composable
actual fun rememberShowMessage(): (String) -> Unit = remember { {} }

@Composable
actual fun rememberDrawingImageSaver(): (bitmap: ImageBitmap, name: String) -> String? =
    remember {
        saver@{ bitmap, name ->
            val bytes = bitmap.encodeToPng() ?: return@saver null
            try {
                // Same app-data root the desktop database uses (~/.paper).
                val dir = File(System.getProperty("user.home"), ".paper/images")
                dir.mkdirs()
                val file = File(dir, "$name.png")
                file.writeBytes(bytes)
                file.toURI().toString()
            } catch (_: Exception) {
                null
            }
        }
    }

@Composable
actual fun rememberMediaCaptureActions(onAddImage: (ImageChooserType) -> Unit): MediaCaptureActions =
    MediaCaptureActions(takePhoto = null, pickImage = null)
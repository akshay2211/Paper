@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package io.ak1.paper.feature.note.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import io.ak1.paper.domain.model.ImageChooserType
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithBytes
import platform.Foundation.writeToURL

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

@Composable
actual fun rememberShowMessage(): (String) -> Unit = remember { {} }

@Composable
actual fun rememberDrawingImageSaver(): (bitmap: ImageBitmap, name: String) -> String? =
    remember {
        saver@{ bitmap, name ->
            val bytes = Image.makeFromBitmap(bitmap.asSkiaBitmap())
                .encodeToData(EncodedImageFormat.PNG)?.bytes ?: return@saver null
            val documents = NSFileManager.defaultManager.URLsForDirectory(
                NSDocumentDirectory, NSUserDomainMask,
            ).firstOrNull() as? NSURL ?: return@saver null
            val imagesDir = documents.URLByAppendingPathComponent("images") ?: return@saver null
            NSFileManager.defaultManager.createDirectoryAtURL(
                imagesDir, withIntermediateDirectories = true, attributes = null, error = null,
            )
            val fileUrl = imagesDir.URLByAppendingPathComponent("$name.png") ?: return@saver null
            val data = bytes.usePinned { pinned ->
                NSData.dataWithBytes(pinned.addressOf(0), bytes.size.toULong())
            }
            if (data.writeToURL(fileUrl, atomically = true)) fileUrl.absoluteString else null
        }
    }

@Composable
actual fun rememberMediaCaptureActions(onAddImage: (ImageChooserType) -> Unit): MediaCaptureActions =
    MediaCaptureActions(takePhoto = null, pickImage = null)
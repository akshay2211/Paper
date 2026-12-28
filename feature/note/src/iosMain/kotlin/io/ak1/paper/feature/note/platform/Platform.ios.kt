package io.ak1.paper.feature.note.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.ak1.paper.domain.model.ImageChooserType

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

@Composable
actual fun rememberShowMessage(): (String) -> Unit = remember { {} }

@Composable
actual fun rememberMediaCaptureActions(onAddImage: (ImageChooserType) -> Unit): MediaCaptureActions =
    MediaCaptureActions(takePhoto = null, pickImage = null)
@file:OptIn(ExperimentalPermissionsApi::class)

package io.ak1.paper.feature.note.platform

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.rememberPermissionState
import io.ak1.paper.domain.model.ImageChooserType

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

@Composable
actual fun rememberShowMessage(): (String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }
}

@Composable
actual fun rememberMediaCaptureActions(onAddImage: (ImageChooserType) -> Unit): MediaCaptureActions {
    val context = LocalContext.current
    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA) { isGranted ->
        if (isGranted) onAddImage(ImageChooserType.CAMERA)
    }
    val hasCamera = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA)
    }
    return MediaCaptureActions(
        takePhoto = if (!hasCamera) null else {
            {
                when (cameraPermissionState.status) {
                    PermissionStatus.Granted -> onAddImage(ImageChooserType.CAMERA)
                    is PermissionStatus.Denied -> cameraPermissionState.launchPermissionRequest()
                }
            }
        },
        pickImage = { onAddImage(ImageChooserType.GALLERY) },
    )
}
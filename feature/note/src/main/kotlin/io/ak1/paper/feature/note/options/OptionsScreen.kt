@file:OptIn(ExperimentalPermissionsApi::class)

package io.ak1.paper.feature.note.options

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.rememberPermissionState
import io.ak1.paper.core.ui.Destinations
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.add_doodle
import io.ak1.paper.core.ui.generated.resources.add_image
import io.ak1.paper.core.ui.generated.resources.ic_camera
import io.ak1.paper.core.ui.generated.resources.ic_doodle
import io.ak1.paper.core.ui.generated.resources.ic_image
import io.ak1.paper.core.ui.generated.resources.take_photo
import io.ak1.paper.domain.model.ImageChooserType
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

data class Menu(val icon: DrawableResource, val label: StringResource)

private const val cameraPermission = Manifest.permission.CAMERA

@Composable
fun OptionsScreen(navigateTo: (String) -> Unit, backPress: () -> Unit) {
    val context = LocalContext.current
    val optionsViewModel = koinViewModel<OptionsViewModel>()

    val cameraPermissionState = rememberPermissionState(cameraPermission) { isGranted ->
        if (isGranted) {
            optionsViewModel.onEvent(OptionsEvent.SetImageType(ImageChooserType.CAMERA))
            navigateTo(Destinations.IMAGE_ROUTE)
        }
    }

    val list = mutableListOf(
        Menu(Res.drawable.ic_image, Res.string.add_image),
        Menu(Res.drawable.ic_doodle, Res.string.add_doodle),
    ).apply {
        if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA)) {
            add(0, Menu(Res.drawable.ic_camera, Res.string.take_photo))
        }
    }.toList()

    val elevation = ButtonDefaults.buttonElevation(
        defaultElevation = 0.dp,
        pressedElevation = 0.dp,
        hoveredElevation = 0.dp,
        focusedElevation = 0.dp,
    )
    val colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)

    LazyColumn(
        modifier = Modifier
            .padding(3.dp, 12.dp)
            .navigationBarsPadding(),
    ) {
        items(list) { item ->
            Button(
                onClick = {
                    backPress()
                    optionsViewModel.onEvent(OptionsEvent.SetDoodleId())
                    optionsViewModel.onEvent(OptionsEvent.SetImageId())
                    when (item.icon) {
                        Res.drawable.ic_camera -> when (cameraPermissionState.status) {
                            PermissionStatus.Granted -> {
                                optionsViewModel.onEvent(OptionsEvent.SetImageType(ImageChooserType.CAMERA))
                                navigateTo(Destinations.IMAGE_ROUTE)
                            }
                            is PermissionStatus.Denied -> cameraPermissionState.launchPermissionRequest()
                        }
                        Res.drawable.ic_image -> {
                            optionsViewModel.onEvent(OptionsEvent.SetImageType(ImageChooserType.GALLERY))
                            navigateTo(Destinations.IMAGE_ROUTE)
                        }
                        Res.drawable.ic_doodle -> navigateTo(Destinations.DOODLE_ROUTE)
                    }
                },
                elevation = elevation,
                colors = colors,
            ) {
                Icon(
                    painterResource(item.icon),
                    contentDescription = stringResource(item.label),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(10.dp, 3.dp),
                )
                MenuLabel(stringResource(item.label))
            }
        }
    }
}

@Composable
private fun RowScope.MenuLabel(label: String) {
    Text(
        text = label,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .weight(1f, true)
            .padding(10.dp, 3.dp),
    )
}

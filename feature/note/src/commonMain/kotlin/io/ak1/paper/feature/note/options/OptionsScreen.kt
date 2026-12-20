package io.ak1.paper.feature.note.options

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
import androidx.compose.ui.unit.dp
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.add_doodle
import io.ak1.paper.core.ui.generated.resources.add_image
import io.ak1.paper.core.ui.generated.resources.add_page
import io.ak1.paper.core.ui.generated.resources.ic_camera
import io.ak1.paper.core.ui.generated.resources.ic_doodle
import io.ak1.paper.core.ui.generated.resources.ic_image
import io.ak1.paper.core.ui.generated.resources.ic_text
import io.ak1.paper.core.ui.generated.resources.take_photo
import io.ak1.paper.domain.model.ImageChooserType
import io.ak1.paper.feature.note.platform.rememberMediaCaptureActions
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private class Menu(
    val icon: DrawableResource,
    val label: StringResource,
    val onClick: () -> Unit,
)

/**
 * Content of the note's media options sheet. Camera/gallery rows only appear
 * on platforms whose capture seam provides them; doodles work everywhere.
 */
@Composable
fun NoteOptionsSheet(
    onAddDoodle: () -> Unit,
    onAddImage: (ImageChooserType) -> Unit,
    onAddPage: () -> Unit,
) {
    val capture = rememberMediaCaptureActions(onAddImage)

    val list = buildList {
        add(Menu(Res.drawable.ic_text, Res.string.add_page, onAddPage))
        capture.takePhoto?.let { add(Menu(Res.drawable.ic_camera, Res.string.take_photo, it)) }
        capture.pickImage?.let { add(Menu(Res.drawable.ic_image, Res.string.add_image, it)) }
        add(Menu(Res.drawable.ic_doodle, Res.string.add_doodle, onAddDoodle))
    }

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
                onClick = item.onClick,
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

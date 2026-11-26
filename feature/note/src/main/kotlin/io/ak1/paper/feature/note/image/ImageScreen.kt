@file:OptIn(ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.note.image

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.toBitmap
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.ic_back
import io.ak1.paper.core.ui.generated.resources.ic_check
import io.ak1.paper.core.ui.generated.resources.ic_trash
import io.ak1.paper.domain.model.ImageChooserType
import io.ak1.paper.feature.note.util.clickImage
import io.ak1.paper.feature.note.util.saveImage
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ImageScreen(noteId: String, chooser: ImageChooserType, backPress: () -> Unit) {
    val imageViewModel = koinViewModel<ImageViewModel>(parameters = { parametersOf(noteId, chooser) })
    val uiState by imageViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val bitmap = remember { mutableStateOf<Bitmap?>(null) }
    val imageData = remember { mutableStateOf<Uri?>(null) }
    val currentPhotoPath = remember { mutableStateOf("") }
    val imageClickedUri = remember { mutableStateOf<Uri?>(null) }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) {
            imageData.value = imageClickedUri.value
            imageViewModel.onEvent(ImageEvent.ChangeImageType(ImageChooserType.NONE))
        } else backPress()
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { result ->
        if (result == null) {
            backPress()
            return@rememberLauncherForActivityResult
        }
        imageViewModel.onEvent(ImageEvent.ChangeImageType(ImageChooserType.NONE))
        imageData.value = result
    }

    LaunchedEffect(uiState.openImageChooser) {
        when (uiState.openImageChooser) {
            ImageChooserType.CAMERA -> context.clickImage(currentPhotoPath) {
                imageClickedUri.value = it
                takePicture.launch(it)
            }
            ImageChooserType.GALLERY -> gallery.launch("image/*")
            ImageChooserType.NONE -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                title = { Text(text = "Add Image", color = MaterialTheme.colorScheme.primary) },
                navigationIcon = { PaperIconButton(icon = Res.drawable.ic_back, onClick = backPress) },
                actions = {
                    PaperIconButton(icon = Res.drawable.ic_check) {
                        val uri = context.saveImage(bitmap.value, uiState.image.imageId)
                        imageViewModel.onEvent(ImageEvent.Save(uri, bitmap.value))
                        backPress()
                    }
                    PaperIconButton(icon = Res.drawable.ic_trash) {}
                },
            )
        },
    ) { paddingValues ->
        imageData.value?.let { data ->
            Image(
                painter = rememberAsyncImagePainter(
                    model = data,
                    onState = { state ->
                        if (state is AsyncImagePainter.State.Success) {
                            bitmap.value = state.result.image.toBitmap()
                        }
                    },
                ),
                contentDescription = "Image",
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize(),
                contentScale = ContentScale.FillWidth,
            )
        }
    }
}

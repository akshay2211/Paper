package io.ak1.paper.feature.note.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.compose.runtime.MutableState
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Bitmap.getEncodedString(): String? = Base64.encodeToString(
    ByteArrayOutputStream().apply {
        val w = 360
        val h = this@getEncodedString.height * w / this@getEncodedString.width
        Bitmap.createScaledBitmap(this@getEncodedString, w, h, false)
            .compress(Bitmap.CompressFormat.PNG, 99, this)
    }.toByteArray(),
    Base64.NO_WRAP,
)

@Throws(IllegalArgumentException::class)
fun String.convertToBitmap(): Bitmap? {
    val bytes = Base64.decode(this, Base64.NO_WRAP)
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}

fun Context.clickImage(currentPhotoPath: MutableState<String>, callback: (Uri) -> Unit) {
    val photoFile: File? = try {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val storageDir = getExternalFilesDir("${Environment.DIRECTORY_PICTURES}/Paper")
        if (storageDir?.exists() == true) storageDir.mkdir()
        File.createTempFile("JPEG_${stamp}_", ".jpg", storageDir).apply {
            currentPhotoPath.value = absolutePath
        }
    } catch (_: IOException) {
        null
    }
    photoFile?.also {
        // Authority is configured in :app's resValue as "${applicationId}.file_provider";
        // we compute the same string from the running package so debug/release both work.
        val uri: Uri = FileProvider.getUriForFile(this, "$packageName.file_provider", it)
        callback(uri)
    }
}

internal fun Context.saveImage(bitmap: Bitmap?, imageName: String): Uri? {
    var uri: Uri? = null
    try {
        val fileName = "$imageName.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Paper")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            } else {
                val directory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val file = File("$directory/Paper", fileName)
                if (file.exists()) file.mkdir()
                put(MediaStore.MediaColumns.DATA, file.absolutePath)
            }
        }
        uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        uri?.let {
            contentResolver.openOutputStream(it)?.use { output ->
                bitmap?.compress(Bitmap.CompressFormat.PNG, 0, output)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.apply {
                    clear()
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                contentResolver.update(uri, values, null, null)
            }
        }
        return uri
    } catch (e: Exception) {
        if (uri != null) contentResolver.delete(uri, null, null)
        throw e
    }
}

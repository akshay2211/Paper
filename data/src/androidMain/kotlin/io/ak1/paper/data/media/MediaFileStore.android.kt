package io.ak1.paper.data.media

import android.content.Context
import android.net.Uri
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidMediaFileStore(private val context: Context) : MediaFileStore {

    override suspend fun read(uri: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            // Capture uris are content:// (MediaStore / FileProvider);
            // downloaded blobs are plain files under filesDir.
            if (uri.startsWith("content:")) {
                context.contentResolver.openInputStream(Uri.parse(uri))?.use { it.readBytes() }
            } else {
                val file = if (uri.startsWith("file:")) File(java.net.URI(uri)) else File(uri)
                file.takeIf { it.isFile }?.readBytes()
            }
        }.getOrNull()
    }

    override suspend fun write(mediaId: String, bytes: ByteArray): String =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "media").apply { mkdirs() }
            val file = File(dir, mediaId)
            file.writeBytes(bytes)
            Uri.fromFile(file).toString()
        }
}

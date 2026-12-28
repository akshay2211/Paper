package io.ak1.paper.data.media

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DesktopMediaFileStore : MediaFileStore {

    private val dir = File(System.getProperty("user.home"), ".paper/media")

    override suspend fun read(uri: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val file = if (uri.startsWith("file:")) File(java.net.URI(uri)) else File(uri)
            file.takeIf { it.isFile }?.readBytes()
        }.getOrNull()
    }

    override suspend fun write(mediaId: String, bytes: ByteArray): String =
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            val file = File(dir, mediaId)
            file.writeBytes(bytes)
            file.absolutePath
        }
}

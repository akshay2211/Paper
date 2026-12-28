@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package io.ak1.paper.data.media

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithBytes
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.posix.memcpy

class IosMediaFileStore : MediaFileStore {

    private val dir: String by lazy {
        val docs = NSSearchPathForDirectoriesInDomains(
            NSDocumentDirectory, NSUserDomainMask, true,
        ).first() as String
        val media = "$docs/media"
        NSFileManager.defaultManager.createDirectoryAtPath(
            media, withIntermediateDirectories = true, attributes = null, error = null,
        )
        media
    }

    override suspend fun read(uri: String): ByteArray? {
        val path = uri.removePrefix("file://")
        val data = NSData.dataWithContentsOfFile(path) ?: return null
        val length = data.length.toInt()
        if (length == 0) return ByteArray(0)
        val bytes = ByteArray(length)
        bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        return bytes
    }

    override suspend fun write(mediaId: String, bytes: ByteArray): String {
        val path = "$dir/$mediaId"
        val data = if (bytes.isEmpty()) {
            NSData()
        } else {
            bytes.usePinned { NSData.dataWithBytes(it.addressOf(0), bytes.size.toULong()) }
        }
        data.writeToFile(path, atomically = true)
        return path
    }
}

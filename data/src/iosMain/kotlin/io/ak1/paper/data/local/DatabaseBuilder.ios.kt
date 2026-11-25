@file:OptIn(ExperimentalForeignApi::class)

package io.ak1.paper.data.local

import androidx.room.Room
import kotlinx.cinterop.ExperimentalForeignApi
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

fun buildAppDatabase(): AppDatabase {
    val documentDirectory = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = false,
        error = null,
    )
    val path = requireNotNull(documentDirectory?.path) { "Unable to resolve documents directory" }
    return Room.databaseBuilder<AppDatabase>("$path/$DATABASE_NAME")
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .buildConfigured()
}

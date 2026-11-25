package io.ak1.paper.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import java.io.File

fun buildAppDatabase(): AppDatabase {
    val dbFile = File(System.getProperty("user.home"), ".paper/$DATABASE_NAME")
    dbFile.parentFile?.mkdirs()
    return Room.databaseBuilder<AppDatabase>(dbFile.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .buildConfigured()
}

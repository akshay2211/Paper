@file:OptIn(ExperimentalForeignApi::class)

package io.ak1.paper.data.di

import io.ak1.paper.data.local.buildAppDatabase
import io.ak1.paper.data.media.IosMediaFileStore
import io.ak1.paper.data.media.MediaFileStore
import kotlinx.cinterop.ExperimentalForeignApi
import io.ak1.paper.data.preferences.PREFERENCES_FILE
import io.ak1.paper.data.preferences.createPreferencesDataStore
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

actual val platformDataModule: Module = module {
    single { buildAppDatabase() }
    single<MediaFileStore> { IosMediaFileStore() }
    single {
        createPreferencesDataStore {
            val documentDirectory = NSFileManager.defaultManager.URLForDirectory(
                directory = NSDocumentDirectory,
                inDomain = NSUserDomainMask,
                appropriateForURL = null,
                create = false,
                error = null,
            )
            requireNotNull(documentDirectory?.path) { "Unable to resolve documents directory" } +
                "/$PREFERENCES_FILE"
        }
    }
}

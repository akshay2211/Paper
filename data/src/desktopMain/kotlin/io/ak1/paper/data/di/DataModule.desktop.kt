package io.ak1.paper.data.di

import io.ak1.paper.data.local.buildAppDatabase
import io.ak1.paper.data.media.DesktopMediaFileStore
import io.ak1.paper.data.media.MediaFileStore
import io.ak1.paper.data.preferences.PREFERENCES_FILE
import io.ak1.paper.data.preferences.createPreferencesDataStore
import java.io.File
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformDataModule: Module = module {
    single { buildAppDatabase() }
    single<MediaFileStore> { DesktopMediaFileStore() }
    single {
        createPreferencesDataStore {
            val dir = File(System.getProperty("user.home"), ".paper")
            dir.mkdirs()
            File(dir, PREFERENCES_FILE).absolutePath
        }
    }
}

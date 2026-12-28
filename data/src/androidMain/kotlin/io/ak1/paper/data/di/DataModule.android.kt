package io.ak1.paper.data.di

import io.ak1.paper.data.local.buildAppDatabase
import io.ak1.paper.data.media.AndroidMediaFileStore
import io.ak1.paper.data.media.MediaFileStore
import io.ak1.paper.data.preferences.PREFERENCES_FILE
import io.ak1.paper.data.preferences.createPreferencesDataStore
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformDataModule: Module = module {
    single { buildAppDatabase(androidContext()) }
    single<MediaFileStore> { AndroidMediaFileStore(androidContext()) }
    single {
        // Same file the pre-KMP preferencesDataStore(name = "settings") delegate used.
        createPreferencesDataStore {
            androidContext().filesDir.resolve("datastore/$PREFERENCES_FILE").absolutePath
        }
    }
}

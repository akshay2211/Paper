package io.ak1.paper.data.di

import io.ak1.paper.data.local.AppDatabase
import io.ak1.paper.data.preferences.PreferencesRepositoryImpl
import io.ak1.paper.data.repository.BlocksRepositoryImpl
import io.ak1.paper.data.repository.DoodlesRepositoryImpl
import io.ak1.paper.data.repository.FoldersRepositoryImpl
import io.ak1.paper.data.repository.ImageRepositoryImpl
import io.ak1.paper.data.repository.NotesRepositoryImpl
import io.ak1.paper.data.repository.SyncLocalStoreImpl
import io.ak1.paper.data.repository.UndoableNoteDeletionImpl
import io.ak1.paper.data.repository.VersionsRepositoryImpl
import io.ak1.paper.domain.model.VersionPolicy
import io.ak1.paper.domain.repository.BlocksRepository
import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.domain.repository.FoldersRepository
import io.ak1.paper.domain.repository.ImageRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.PreferencesRepository
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import io.ak1.paper.domain.repository.VersionsRepository
import io.ak1.paper.domain.sync.SyncLocalStore
import io.ak1.paper.domain.sync.SyncStatusSource
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Provides the [AppDatabase] and preferences DataStore singles; building them
 * needs platform context / file paths.
 */
expect val platformDataModule: Module

val dataModule = module {
    includes(platformDataModule)

    single { get<AppDatabase>().noteDao() }
    single { get<AppDatabase>().doodleDao() }
    single { get<AppDatabase>().imageDao() }
    single { get<AppDatabase>().folderDao() }
    single { get<AppDatabase>().blockDao() }
    single { get<AppDatabase>().versionDao() }
    single { get<AppDatabase>().syncDao() }

    // Consumed by an optional sync backend (local modules); harmless otherwise.
    single { SyncLocalStoreImpl(get(), get()) }
    single<SyncLocalStore> { get<SyncLocalStoreImpl>() }
    single<SyncStatusSource> { get<SyncLocalStoreImpl>() }

    single<PreferencesRepository> { PreferencesRepositoryImpl(get()) }
    single<DoodlesRepository> { DoodlesRepositoryImpl(get()) }
    single<ImageRepository> { ImageRepositoryImpl(get()) }
    single<NotesRepository> { NotesRepositoryImpl(get(), get(), get(), get(), get()) }
    single<FoldersRepository> { FoldersRepositoryImpl(get(), get()) }
    single<BlocksRepository> { BlocksRepositoryImpl(get(), get()) }
    single<UndoableNoteDeletion> { UndoableNoteDeletionImpl(get(), get(), get(), get()) }

    // Retention default; a signed-in entitlement may override this single later.
    single { VersionPolicy() }
    single<VersionsRepository> { VersionsRepositoryImpl(get(), get(), get(), get()) }
}

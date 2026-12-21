package io.ak1.paper.di

import io.ak1.paper.data.InMemoryDoodlesRepository
import io.ak1.paper.data.InMemoryBlocksRepository
import io.ak1.paper.data.InMemoryFoldersRepository
import io.ak1.paper.data.InMemoryImageRepository
import io.ak1.paper.data.InMemoryNotesRepository
import io.ak1.paper.data.InMemoryUndoableNoteDeletion
import io.ak1.paper.data.InMemoryVersionsRepository
import io.ak1.paper.data.PersistentFoldersRepository
import io.ak1.paper.data.PersistentNotesRepository
import io.ak1.paper.data.PersistentPreferencesRepository
import io.ak1.paper.data.WebFoldersStore
import io.ak1.paper.data.WebNotesStore
import io.ak1.paper.data.welcomeNote
import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.domain.repository.BlocksRepository
import io.ak1.paper.domain.repository.FoldersRepository
import io.ak1.paper.domain.repository.ImageRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.PreferencesRepository
import io.ak1.paper.domain.model.VersionPolicy
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import io.ak1.paper.domain.repository.VersionsRepository
import io.ak1.paper.domain.sync.NoOpSyncStatusSource
import io.ak1.paper.domain.sync.SyncStatusSource
import org.koin.core.module.Module
import org.koin.dsl.module

private val webDataModule = module {
    single { InMemoryDoodlesRepository() }
    single { InMemoryImageRepository() }
    single { InMemoryFoldersRepository(WebFoldersStore.load() ?: emptyList()) }
    single<FoldersRepository> { PersistentFoldersRepository(get()) }
    single<NotesRepository> {
        // A stored empty list means the user deleted everything — only seed the
        // welcome note when nothing has ever been persisted.
        val seed = WebNotesStore.load() ?: listOf(welcomeNote())
        PersistentNotesRepository(InMemoryNotesRepository(seed, get(), get(), get()))
    }
    single<DoodlesRepository> { get<InMemoryDoodlesRepository>() }
    single<ImageRepository> { get<InMemoryImageRepository>() }
    single<PreferencesRepository> { PersistentPreferencesRepository() }
    single<UndoableNoteDeletion> { InMemoryUndoableNoteDeletion(get(), get(), get()) }
    single<BlocksRepository> { InMemoryBlocksRepository(get()) }
    single { VersionPolicy() }
    single<VersionsRepository> { InMemoryVersionsRepository(get(), get(), get()) }
    // Web has no local sync store; the home sync indicator is inert here
    // (the account is always null, so it's hidden anyway).
    single<SyncStatusSource> { NoOpSyncStatusSource }
}

actual val platformDataModules: List<Module> = listOf(webDataModule)

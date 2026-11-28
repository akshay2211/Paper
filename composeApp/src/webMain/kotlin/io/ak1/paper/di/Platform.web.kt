package io.ak1.paper.di

import io.ak1.paper.data.InMemoryDoodlesRepository
import io.ak1.paper.data.InMemoryImageRepository
import io.ak1.paper.data.InMemoryNotesRepository
import io.ak1.paper.data.InMemoryUndoableNoteDeletion
import io.ak1.paper.data.PersistentNotesRepository
import io.ak1.paper.data.PersistentPreferencesRepository
import io.ak1.paper.data.WebNotesStore
import io.ak1.paper.data.welcomeNote
import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.domain.repository.ImageRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.PreferencesRepository
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import org.koin.core.module.Module
import org.koin.dsl.module

private val webDataModule = module {
    single<NotesRepository> {
        // A stored empty list means the user deleted everything — only seed the
        // welcome note when nothing has ever been persisted.
        val seed = WebNotesStore.load() ?: listOf(welcomeNote())
        PersistentNotesRepository(InMemoryNotesRepository(seed))
    }
    single<DoodlesRepository> { InMemoryDoodlesRepository() }
    single<ImageRepository> { InMemoryImageRepository() }
    single<PreferencesRepository> { PersistentPreferencesRepository() }
    single<UndoableNoteDeletion> { InMemoryUndoableNoteDeletion(get(), get(), get()) }
}

actual val platformDataModules: List<Module> = listOf(webDataModule)

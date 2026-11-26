package io.ak1.paper.di

import io.ak1.paper.data.InMemoryDoodlesRepository
import io.ak1.paper.data.InMemoryImageRepository
import io.ak1.paper.data.InMemoryNotesRepository
import io.ak1.paper.data.InMemoryPreferencesRepository
import io.ak1.paper.data.InMemoryUndoableNoteDeletion
import io.ak1.paper.data.welcomeNote
import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.domain.repository.ImageRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.PreferencesRepository
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import org.koin.core.module.Module
import org.koin.dsl.module

private val webDataModule = module {
    single<NotesRepository> { InMemoryNotesRepository(seed = listOf(welcomeNote())) }
    single<DoodlesRepository> { InMemoryDoodlesRepository() }
    single<ImageRepository> { InMemoryImageRepository() }
    single<PreferencesRepository> { InMemoryPreferencesRepository() }
    single<UndoableNoteDeletion> { InMemoryUndoableNoteDeletion(get(), get(), get()) }
}

actual val platformDataModules: List<Module> = listOf(webDataModule)

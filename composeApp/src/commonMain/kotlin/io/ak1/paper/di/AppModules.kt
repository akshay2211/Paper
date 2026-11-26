package io.ak1.paper.di

import io.ak1.paper.feature.home.homeModule
import io.ak1.paper.feature.search.searchModule
import io.ak1.paper.note.NoteEditorViewModel
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kotlin.random.Random
import kotlin.random.nextInt

val utilsModule = module {
    factory { Random.nextInt(0..17) }
}

val noteEditorModule = module {
    viewModel { (noteId: String) -> NoteEditorViewModel(noteId, get(), get()) }
}

/** Storage bindings: Room + DataStore on desktop/iOS, in-memory on the web. */
expect val platformDataModules: List<Module>

fun initPaperKoin() {
    startKoin {
        modules(
            platformDataModules + listOf(
                utilsModule,
                noteEditorModule,
                homeModule,
                searchModule,
            ),
        )
    }
}

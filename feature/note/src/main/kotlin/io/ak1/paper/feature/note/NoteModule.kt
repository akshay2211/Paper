package io.ak1.paper.feature.note

import io.ak1.paper.domain.model.ImageChooserType
import io.ak1.paper.feature.note.doodle.DoodleViewModel
import io.ak1.paper.feature.note.image.ImageViewModel
import io.ak1.paper.feature.note.preview.PreviewViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val noteModule = module {
    viewModel { (noteId: String) -> NoteViewModel(noteId, get(), get()) }
    viewModel { (noteId: String, doodleId: String) -> DoodleViewModel(noteId, doodleId, get(), get()) }
    viewModel { (noteId: String, chooser: ImageChooserType) -> ImageViewModel(noteId, chooser, get()) }
    viewModel { (noteId: String, initialIndex: Int) -> PreviewViewModel(noteId, initialIndex, get(), get(), get()) }
}

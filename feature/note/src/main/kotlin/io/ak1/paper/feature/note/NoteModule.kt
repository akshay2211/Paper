package io.ak1.paper.feature.note

import io.ak1.paper.feature.note.doodle.DoodleViewModel
import io.ak1.paper.feature.note.image.ImageViewModel
import io.ak1.paper.feature.note.options.OptionsViewModel
import io.ak1.paper.feature.note.preview.PreviewViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val noteModule = module {
    viewModelOf(::NoteViewModel)
    viewModelOf(::OptionsViewModel)
    viewModelOf(::ImageViewModel)
    viewModelOf(::PreviewViewModel)
    viewModelOf(::DoodleViewModel)
}

package io.ak1.paper.feature.note

import io.ak1.paper.domain.model.ImageChooserType
import io.ak1.paper.feature.note.doodle.DoodleViewModel
import io.ak1.paper.feature.note.editor.BLOCK_LAB_NOTE_ID
import io.ak1.paper.feature.note.editor.BlockEditorViewModel
import io.ak1.paper.feature.note.image.ImageViewModel
import io.ak1.paper.feature.note.preview.PreviewViewModel
import io.ak1.paper.feature.note.versions.VersionHistoryViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val noteModule = module {
    viewModel { (noteId: String) -> NoteViewModel(noteId, get(), get()) }
    viewModel { (noteId: String, doodleId: String) -> DoodleViewModel(noteId, doodleId, get(), get()) }
    viewModel { (noteId: String, chooser: ImageChooserType) -> ImageViewModel(noteId, chooser, get()) }
    viewModel { (noteId: String, initialIndex: Int) -> PreviewViewModel(noteId, initialIndex, get(), get(), get()) }
    // The Labs note starts with demo content; real notes start from their backfill.
    viewModel { (noteId: String, folderId: String) ->
        BlockEditorViewModel(
            noteId = noteId,
            defaultFolderId = folderId,
            seedSampleIfEmpty = noteId == BLOCK_LAB_NOTE_ID,
            blocksRepository = get(),
            notesRepository = get(),
            doodlesRepository = get(),
            imageRepository = get(),
            undoableDeletion = get(),
            aiService = get(),
            versionsRepository = get(),
        )
    }
    viewModel { (noteId: String) -> VersionHistoryViewModel(noteId, get()) }
}

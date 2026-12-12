package io.ak1.paper.feature.note

import io.ak1.paper.domain.model.Doodle
import io.ak1.paper.domain.model.Image
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.feature.note.editor.DoodleBlock
import io.ak1.paper.feature.note.editor.ImageBlock
import io.ak1.paper.feature.note.editor.unlinkedMediaBlocks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UnlinkedMediaTest {

    private fun note(doodles: List<Doodle> = emptyList(), images: List<Image> = emptyList()) =
        NoteWithDoodleAndImage(
            note = Note(noteId = "n1", folderId = "default", description = ""),
            doodleList = doodles,
            imageList = images,
        )

    @Test
    fun mediaNeverSeenAsBlocksGetsAdopted() {
        val result = unlinkedMediaBlocks(
            note(
                doodles = listOf(Doodle(doodleId = "d1", attachedNoteId = "n1", rawText = "")),
                images = listOf(Image(imageId = "i1", attachedNoteId = "n1")),
            ),
            knownMediaIds = emptySet(),
        )
        assertEquals(2, result.size)
        assertTrue(result[0] is DoodleBlock && (result[0] as DoodleBlock).mediaId == "d1")
        assertTrue(result[1] is ImageBlock && (result[1] as ImageBlock).mediaId == "i1")
    }

    @Test
    fun knownMediaIsNotReAdopted() {
        // "known" includes tombstoned blocks: deleting a media block must not
        // cause the media to reappear on the next note emission
        val result = unlinkedMediaBlocks(
            note(doodles = listOf(Doodle(doodleId = "d1", attachedNoteId = "n1", rawText = ""))),
            knownMediaIds = setOf("d1"),
        )
        assertEquals(0, result.size)
    }
}

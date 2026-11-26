package io.ak1.paper.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class NoteModelsTest {

    private fun note() = Note(folderId = DEFAULT_FOLDER_ID, description = "body")

    @Test
    fun newNotesGetDistinctIdsAndTimestamps() {
        val a = note()
        val b = note()
        assertNotEquals(a.noteId, b.noteId)
        assertTrue(a.createdOn > 0)
        assertEquals(a.createdOn, a.updatedOn)
    }

    @Test
    fun uriListMergesDoodlesAndImagesNewestFirst() {
        val parent = note()
        val withMedia = NoteWithDoodleAndImage(
            note = parent,
            doodleList = listOf(
                Doodle(attachedNoteId = parent.noteId, rawText = "{}", base64Text = "", uri = "d1", updatedOn = 10),
                Doodle(attachedNoteId = parent.noteId, rawText = "{}", base64Text = "", uri = "d2", updatedOn = 40),
            ),
            imageList = listOf(
                Image(attachedNoteId = parent.noteId, imageText = "", uri = "i1", updatedOn = 30),
                Image(attachedNoteId = parent.noteId, imageText = "", uri = "i2", updatedOn = 20),
            ),
        )

        val uris = withMedia.getUriList()

        assertEquals(listOf("d2", "i1", "i2", "d1"), uris.map { it.uri })
    }

    @Test
    fun uriListFlagsDoodles() {
        val parent = note()
        val withMedia = NoteWithDoodleAndImage(
            note = parent,
            doodleList = listOf(Doodle(attachedNoteId = parent.noteId, rawText = "{}", base64Text = "", uri = "d")),
            imageList = listOf(Image(attachedNoteId = parent.noteId, imageText = "", uri = "i")),
        )

        val byUri = withMedia.getUriList().associateBy { it.uri }

        assertTrue(byUri.getValue("d").isDoodle)
        assertFalse(byUri.getValue("i").isDoodle)
    }

    @Test
    fun uriListIsEmptyForTextOnlyNote() {
        assertTrue(NoteWithDoodleAndImage(note = note()).getUriList().isEmpty())
    }
}

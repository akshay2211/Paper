package io.ak1.paper.feature.note

import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.feature.note.editor.PageBlock
import io.ak1.paper.feature.note.editor.pageTitleOf
import io.ak1.paper.feature.note.editor.toDomain
import io.ak1.paper.feature.note.editor.toProto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * A PAGE block stores its child note id in [NoteBlock.mediaId] and its cached
 * title in [NoteBlock.markdown] — so it round-trips through the existing block
 * model with no new column.
 */
class NestedPageMappingTest {

    @Test
    fun pageBlockRoundTripsThroughDomain() {
        val domain = NoteBlock(
            noteId = "parent",
            type = BlockType.PAGE,
            orderKey = "a",
            mediaId = "child-1",
            markdown = "My Page",
        )

        val proto = domain.toProto()
        assertIs<PageBlock>(proto)
        assertEquals("child-1", proto.childNoteId)
        assertEquals("My Page", proto.title)

        val back = proto.toDomain("parent", createdOn = null)
        assertEquals(BlockType.PAGE, back.type)
        assertEquals("child-1", back.mediaId)
        assertEquals("My Page", back.markdown)
    }

    @Test
    fun pageTitleStripsLeadingBlockMarkers() {
        assertEquals("Trip plan", pageTitleOf("# Trip plan\nmore lines"))
        assertEquals("Groceries", pageTitleOf("\n\n- Groceries"))
        assertEquals("Call Sam", pageTitleOf("[ ] Call Sam"))
        assertEquals("", pageTitleOf("   \n  "))
    }
}

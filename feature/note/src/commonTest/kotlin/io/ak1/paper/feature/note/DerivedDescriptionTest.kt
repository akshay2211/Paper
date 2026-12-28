package io.ak1.paper.feature.note

import io.ak1.paper.feature.note.editor.DividerBlock
import io.ak1.paper.feature.note.editor.ImageBlock
import io.ak1.paper.feature.note.editor.TextBlock
import io.ak1.paper.feature.note.editor.TextBlockKind
import io.ak1.paper.feature.note.editor.derivedDescription
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The description written back to the note row is a markdown-ish flattening of
 * the text blocks — it keeps home previews, search, and legacy devices working
 * while blocks are the source of truth.
 */
class DerivedDescriptionTest {

    private fun text(kind: TextBlockKind, body: String, checked: Boolean = false, indent: Int = 0) =
        TextBlock(kind = kind, checked = checked, indent = indent).apply { state.setText(body) }

    @Test
    fun flattensEveryTextKindWithItsPrefix() {
        val blocks = listOf(
            text(TextBlockKind.HEADING1, "Trip"),
            text(TextBlockKind.PARAGRAPH, "Plain"),
            text(TextBlockKind.TODO, "Done", checked = true),
            text(TextBlockKind.TODO, "Open"),
            text(TextBlockKind.BULLET, "Nested", indent = 1),
            text(TextBlockKind.QUOTE, "Wise words"),
            ImageBlock(),
            DividerBlock(),
        )
        assertEquals(
            """
            # Trip
            Plain
            [x] Done
            [ ] Open
              - Nested
            > Wise words
            """.trimIndent(),
            derivedDescription(blocks),
        )
    }

    @Test
    fun blankBlocksAndMediaProduceNothing() {
        assertEquals("", derivedDescription(listOf(text(TextBlockKind.PARAGRAPH, "  "), ImageBlock(), DividerBlock())))
    }
}

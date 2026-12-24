package io.ak1.paper.feature.note

import io.ak1.paper.feature.note.editor.BlockEditorState
import io.ak1.paper.feature.note.editor.DividerBlock
import io.ak1.paper.feature.note.editor.MAX_INDENT
import io.ak1.paper.feature.note.editor.ProtoBlock
import io.ak1.paper.feature.note.editor.TextBlock
import io.ak1.paper.feature.note.editor.TextBlockKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * One test per editor-toolbar operation (the actions the floating toolbar
 * triggers): block-kind conversion, todo toggle, indent, divider insert, undo.
 * State-level so each action is pinned independently of the compose UI.
 */
class ToolbarActionsTest {

    private fun editor(vararg blocks: ProtoBlock) =
        BlockEditorState().apply { this.blocks.addAll(blocks) }

    private fun text(body: String, kind: TextBlockKind = TextBlockKind.PARAGRAPH) =
        TextBlock(kind = kind).apply { state.setText(body) }

    /** Focus a block the way the UI does (onFocusChanged sets focusedBlockId). */
    private fun BlockEditorState.focus(block: TextBlock) {
        focusedBlockId = block.id
    }

    // --- block-kind conversions -------------------------------------------

    @Test
    fun convertFocusedAppliesHeading1() {
        val block = text("title")
        val e = editor(block).apply { focus(block) }

        e.convertFocused(TextBlockKind.HEADING1)

        assertEquals(TextBlockKind.HEADING1, block.kind)
    }

    @Test
    fun convertFocusedToEachKind() {
        for (kind in listOf(
            TextBlockKind.HEADING2,
            TextBlockKind.QUOTE,
            TextBlockKind.CODE,
            TextBlockKind.TODO,
            TextBlockKind.BULLET,
            TextBlockKind.NUMBERED,
        )) {
            val block = text("x")
            val e = editor(block).apply { focus(block) }

            e.convertFocused(kind)

            assertEquals(kind, block.kind, "convert to $kind")
        }
    }

    @Test
    fun reapplyingActiveKindTogglesBackToParagraph() {
        val block = text("x", TextBlockKind.HEADING1)
        val e = editor(block).apply { focus(block) }

        e.convertFocused(TextBlockKind.HEADING1)

        assertEquals(TextBlockKind.PARAGRAPH, block.kind)
    }

    @Test
    fun convertWithNothingFocusedIsANoop() {
        val block = text("x")
        val e = editor(block) // no focus set

        e.convertFocused(TextBlockKind.HEADING1)

        assertEquals(TextBlockKind.PARAGRAPH, block.kind)
    }

    @Test
    fun leavingAListKindClearsIndent() {
        val block = text("item", TextBlockKind.BULLET).apply { indent = 2 }
        val e = editor(block).apply { focus(block) }

        e.convertFocused(TextBlockKind.HEADING1)

        assertEquals(0, block.indent)
    }

    @Test
    fun leavingTodoClearsCheckedState() {
        val block = text("done", TextBlockKind.TODO).apply { checked = true }
        val e = editor(block).apply { focus(block) }

        e.convertFocused(TextBlockKind.BULLET)

        assertFalse(block.checked)
    }

    // --- todo toggle -------------------------------------------------------

    @Test
    fun toggleTodoFlipsCheckedBothWays() {
        val block = text("task", TextBlockKind.TODO)
        val e = editor(block)

        e.toggleTodo(block)
        assertTrue(block.checked)

        e.toggleTodo(block)
        assertFalse(block.checked)
    }

    // --- indent ------------------------------------------------------------

    @Test
    fun indentOnlyAppliesToListKinds() {
        val paragraph = text("p")
        val e = editor(paragraph).apply { focus(paragraph) }

        assertFalse(e.changeIndent(paragraph, 1))
        assertEquals(0, paragraph.indent)
    }

    @Test
    fun indentIncrementsAndOutdentsListItems() {
        val bullet = text("b", TextBlockKind.BULLET)
        val e = editor(bullet).apply { focus(bullet) }

        assertTrue(e.changeIndent(bullet, 1))
        assertEquals(1, bullet.indent)

        assertTrue(e.changeIndent(bullet, -1))
        assertEquals(0, bullet.indent)
    }

    @Test
    fun indentClampsAtBounds() {
        val bullet = text("b", TextBlockKind.BULLET)
        val e = editor(bullet).apply { focus(bullet) }

        repeat(MAX_INDENT + 3) { e.changeIndent(bullet, 1) }
        assertEquals(MAX_INDENT, bullet.indent)

        assertFalse(e.changeIndent(bullet, 1)) // already at max → no-op
    }

    // --- divider insert ----------------------------------------------------

    @Test
    fun insertDividerLandsAfterTheFocusedBlock() {
        val first = text("first")
        val second = text("second")
        val e = editor(first, second).apply { focus(first) }

        e.insertAfterFocused(DividerBlock())

        assertEquals(3, e.blocks.size)
        assertIs<DividerBlock>(e.blocks[1])
    }

    @Test
    fun insertDividerWithNoFocusAppendsAtEnd() {
        val only = text("only")
        val e = editor(only) // no focus

        e.insertAfterFocused(DividerBlock())

        assertIs<DividerBlock>(e.blocks.last())
    }

    // --- undo of an action -------------------------------------------------

    @Test
    fun undoReversesAConversion() {
        val block = text("x")
        val e = editor(block).apply { focus(block) }
        e.convertFocused(TextBlockKind.HEADING1)
        assertTrue(e.canUndo)

        e.undo()

        assertEquals(TextBlockKind.PARAGRAPH, block.kind)
    }

    @Test
    fun undoRemovesAnInsertedDivider() {
        val block = text("x")
        val e = editor(block).apply { focus(block) }
        e.insertAfterFocused(DividerBlock())
        assertEquals(2, e.blocks.size)

        e.undo()

        assertEquals(1, e.blocks.size)
        assertIs<TextBlock>(e.blocks.single())
    }
}

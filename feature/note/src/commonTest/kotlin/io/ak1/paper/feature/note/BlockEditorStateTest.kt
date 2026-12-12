package io.ak1.paper.feature.note

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import io.ak1.paper.feature.note.editor.BlockEditorState
import io.ak1.paper.feature.note.editor.DividerBlock
import io.ak1.paper.feature.note.editor.DoodleBlock
import io.ak1.paper.feature.note.editor.ImageBlock
import io.ak1.paper.feature.note.editor.MAX_INDENT
import io.ak1.paper.feature.note.editor.ProtoBlock
import io.ak1.paper.feature.note.editor.TextBlock
import io.ak1.paper.feature.note.editor.TextBlockKind
import io.ak1.paper.feature.note.editor.normalizeOrderKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Pins the structural editing semantics of the block editor. */
class BlockEditorStateTest {

    private fun editor(vararg blocks: ProtoBlock) =
        BlockEditorState().apply { this.blocks.addAll(blocks) }

    private fun text(body: String, kind: TextBlockKind = TextBlockKind.PARAGRAPH) =
        TextBlock(kind = kind).apply { state.setText(body) }

    private fun BlockEditorState.texts() =
        blocks.filterIsInstance<TextBlock>().map { it.state.annotatedString.text }

    // --- split -------------------------------------------------------------

    @Test
    fun enterSplitsAtCursorAndFocusesTheNewBlock() {
        val block = text("hello world")
        val e = editor(block)
        block.state.selection = TextRange(5)

        e.splitAtCursor(block)

        assertEquals(listOf("hello", " world"), e.texts())
        assertEquals(e.blocks[1].id, e.focusRequest?.blockId)
    }

    @Test
    fun splitPreservesInlineSpansOnBothSides() {
        val block = text("boldtail")
        block.state.addSpanStyle(SpanStyle(fontWeight = FontWeight.Bold), TextRange(0, 8))
        val e = editor(block)
        block.state.selection = TextRange(4)

        e.splitAtCursor(block)

        val head = (e.blocks[0] as TextBlock).state.annotatedString
        val tail = (e.blocks[1] as TextBlock).state.annotatedString
        assertTrue(head.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.start == 0 && it.end == 4 })
        assertTrue(tail.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.start == 0 && it.end == 4 })
    }

    @Test
    fun todoContinuesOnEnterButHeadingEndsAsParagraph() {
        val todo = text("task", TextBlockKind.TODO)
        val heading = text("title", TextBlockKind.HEADING1)
        val e = editor(todo, heading)
        todo.state.selection = TextRange(4)
        heading.state.selection = TextRange(5)

        e.splitAtCursor(todo)
        e.splitAtCursor(heading)

        assertEquals(TextBlockKind.TODO, (e.blocks[1] as TextBlock).kind)
        assertEquals(TextBlockKind.PARAGRAPH, (e.blocks[3] as TextBlock).kind)
    }

    @Test
    fun enterOnEmptyListItemEscapesToParagraph() {
        val block = text("", TextBlockKind.BULLET).apply { indent = 1 }
        val e = editor(block)

        e.splitAtCursor(block)

        assertEquals(1, e.blocks.size)
        assertEquals(TextBlockKind.PARAGRAPH, block.kind)
        assertEquals(0, block.indent)
    }

    @Test
    fun imeNewlineSplitsLikeEnter() {
        val block = text("ab")
        val e = editor(block)
        block.state.setText("a\nb")

        e.handleNewlineInserted(block)

        assertEquals(listOf("a", "b"), e.texts())
    }

    // --- merge / backspace ---------------------------------------------------

    @Test
    fun backspaceDemotesStructuredBlockBeforeMerging() {
        val para = text("first")
        val todo = text("second", TextBlockKind.TODO)
        val e = editor(para, todo)

        assertTrue(e.mergeWithPrevious(todo))
        assertEquals(TextBlockKind.PARAGRAPH, todo.kind)
        assertEquals(2, e.blocks.size)

        assertTrue(e.mergeWithPrevious(todo))
        assertEquals(listOf("firstsecond"), e.texts())
    }

    @Test
    fun backspaceAfterMediaRemovesTheMediaBlock() {
        val image = ImageBlock()
        val para = text("body")
        val e = editor(image, para)

        assertTrue(e.mergeWithPrevious(para))

        assertEquals(1, e.blocks.size)
        assertIs<TextBlock>(e.blocks.single())
    }

    @Test
    fun backspaceOnFirstParagraphIsNotConsumed() {
        val para = text("body")
        val e = editor(para)
        assertFalse(e.mergeWithPrevious(para))
    }

    // --- markdown shortcuts --------------------------------------------------

    @Test
    fun typedPrefixesConvertParagraphs() {
        val e = editor()
        listOf(
            "[] " to TextBlockKind.TODO,
            "- " to TextBlockKind.BULLET,
            "1. " to TextBlockKind.NUMBERED,
            "## " to TextBlockKind.HEADING2,
            "# " to TextBlockKind.HEADING1,
            "> " to TextBlockKind.QUOTE,
            "``` " to TextBlockKind.CODE,
        ).forEach { (prefix, kind) ->
            val block = text("${prefix}body")
            e.blocks.add(block)
            e.maybeApplyShortcut(block)
            assertEquals(kind, block.kind, "prefix '$prefix'")
            assertEquals("body", block.state.annotatedString.text)
        }
    }

    @Test
    fun checkedTodoShortcutStartsChecked() {
        val block = text("[x] done")
        val e = editor(block)
        e.maybeApplyShortcut(block)
        assertEquals(TextBlockKind.TODO, block.kind)
        assertTrue(block.checked)
    }

    @Test
    fun dividerShortcutInsertsADividerAboveTheParagraph() {
        val block = text("--- rest")
        val e = editor(block)
        e.maybeApplyShortcut(block)
        assertIs<DividerBlock>(e.blocks[0])
        assertEquals("rest", block.state.annotatedString.text)
    }

    // --- code blocks ----------------------------------------------------------

    @Test
    fun codeBlockKeepsInnerNewlinesAndExitsOnDoubleEnterAtEnd() {
        val block = text("line1", TextBlockKind.CODE)
        val e = editor(block)

        block.state.setText("line1\nline2")
        e.handleNewlineInserted(block)
        assertEquals(1, e.blocks.size, "inner newline must not split")

        block.state.setText("line1\nline2\n\n")
        block.state.selection = TextRange("line1\nline2\n\n".length)
        e.handleNewlineInserted(block)
        assertEquals(2, e.blocks.size)
        // toText(): paragraph breaks are '\n' there, ' ' in annotatedString
        assertEquals("line1\nline2", block.state.toText())
        assertEquals(TextBlockKind.PARAGRAPH, (e.blocks[1] as TextBlock).kind)
    }

    // --- indent / numbering ----------------------------------------------------

    @Test
    fun indentClampsAndOnlyAppliesToListKinds() {
        val bullet = text("b", TextBlockKind.BULLET)
        val para = text("p")
        val e = editor(bullet, para)

        assertFalse(e.changeIndent(para, 1))
        repeat(5) { e.changeIndent(bullet, 1) }
        assertEquals(MAX_INDENT, bullet.indent)
        assertFalse(e.changeIndent(bullet, 1))
    }

    @Test
    fun orderedNumbersCountPerIndentAndResetAcrossBreaks() {
        val a = text("a", TextBlockKind.NUMBERED)
        val b = text("b", TextBlockKind.NUMBERED).apply { indent = 1 }
        val c = text("c", TextBlockKind.NUMBERED).apply { indent = 1 }
        val d = text("d", TextBlockKind.NUMBERED)
        val breaker = text("plain")
        val f = text("f", TextBlockKind.NUMBERED)
        val e = editor(a, b, c, d, breaker, f)

        val numbers = e.orderedNumbers()
        assertEquals(1, numbers[a.id])
        assertEquals(1, numbers[b.id])
        assertEquals(2, numbers[c.id])
        assertEquals(2, numbers[d.id])
        assertEquals(1, numbers[f.id])
    }

    // --- unified undo -----------------------------------------------------------

    @Test
    fun structuralUndoRestoresCheckboxAndDeletedBlocks() {
        val todo = text("task", TextBlockKind.TODO)
        val extra = text("extra")
        val e = editor(todo, extra)

        e.toggleTodo(todo)
        e.removeBlock(extra)
        assertEquals(1, e.blocks.size)

        e.undo() // restore the deleted block
        assertEquals(2, e.blocks.size)
        assertTrue(todo.checked)

        e.undo() // restore the checkbox
        assertFalse(todo.checked)
    }

    @Test
    fun typingUndoDelegatesToTheBlocksOwnHistoryBeforeStructuralUndo() {
        val block = text("hi")
        val e = editor(block)

        e.toggleTodo(block.also { it.kind = TextBlockKind.TODO }) // structural entry
        block.state.selection = TextRange(2)
        block.state.addTextAfterSelection(" there") // recorded in block history
        e.textEdited(block) // typing marker

        assertEquals("hi there", block.state.annotatedString.text)
        e.undo()
        assertEquals("hi", block.state.annotatedString.text, "typing undo first")
        assertTrue(block.checked, "structural state untouched by typing undo")

        e.undo()
        assertFalse(block.checked, "then the structural change")
    }

    @Test
    fun staleTypingMarkersAreSkipped() {
        val block = text("seed")
        val e = editor(block)
        e.textEdited(block) // marker, but setText cleared the block history
        e.toggleTodo(block.also { it.kind = TextBlockKind.TODO })
        e.textEdited(block) // another stale marker on top

        e.undo()
        assertFalse(block.checked, "stale markers must fall through to structural undo")
    }

    // --- tail focus (tap on empty space) -----------------------------------

    @Test
    fun tailFocusTargetsLastTextBlockAtItsEnd() {
        val para = text("hello")
        val e = editor(para)
        e.focusTail()
        assertEquals(para.id, e.focusRequest?.blockId)
        assertEquals(5, e.focusRequest?.cursor)
        assertEquals(1, e.blocks.size)
    }

    @Test
    fun tailFocusAfterTrailingMediaAppendsAParagraph() {
        val para = text("hi")
        val doodle = DoodleBlock()
        val e = editor(para, doodle)
        e.focusTail()
        assertEquals(3, e.blocks.size)
        val appended = e.blocks.last()
        assertIs<TextBlock>(appended)
        assertEquals(appended.id, e.focusRequest?.blockId)
    }

    // --- order keys ---------------------------------------------------------------

    @Test
    fun normalizeAssignsMissingKeysAndRepairsOrderViolations() {
        val a = TextBlock().apply { orderKey = "V" }
        val moved = TextBlock().apply { orderKey = "k" } // was later, dragged between a and b
        val b = TextBlock().apply { orderKey = "a" }
        val fresh = TextBlock() // new block, no key yet
        val blocks = listOf(a, moved, b, fresh)

        normalizeOrderKeys(blocks)

        assertEquals("V", a.orderKey, "valid keys stay untouched")
        val keys = blocks.map { it.orderKey }
        assertEquals(keys.sorted(), keys, "keys strictly increasing")
        assertEquals(keys.toSet().size, keys.size)
    }

    @Test
    fun corruptSyncedOrderKeysAreRegeneratedNotCrashing() {
        // orderKeys arrive over sync — corrupt bytes must not crash between()
        val bad = TextBlock().apply { orderKey = "!!bad!!" }
        val trailingZero = TextBlock().apply { orderKey = "a0" }
        val good = TextBlock().apply { orderKey = "V" }
        val blocks = listOf(good, bad, trailingZero)

        normalizeOrderKeys(blocks)

        val keys = blocks.map { it.orderKey }
        assertEquals(keys.sorted(), keys)
        assertEquals(3, keys.toSet().size)
        assertTrue(keys.all { key -> key.isNotEmpty() })
    }
}

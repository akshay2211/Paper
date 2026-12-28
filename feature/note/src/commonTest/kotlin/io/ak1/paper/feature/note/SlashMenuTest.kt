package io.ak1.paper.feature.note

import androidx.compose.ui.text.TextRange
import io.ak1.paper.feature.note.editor.BlockEditorState
import io.ak1.paper.feature.note.editor.SlashCommandId
import io.ak1.paper.feature.note.editor.TextBlock
import io.ak1.paper.feature.note.editor.TextBlockKind
import io.ak1.paper.feature.note.editor.filterSlashCommands
import io.ak1.paper.feature.note.editor.slashSpanAt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SlashMenuTest {

    // ---- trigger detection ----

    @Test
    fun slashAtLineStartTriggers() {
        val span = slashSpanAt("/he", cursor = 3)
        assertEquals(0, span?.start)
        assertEquals("he", span?.query)
    }

    @Test
    fun slashAfterSpaceTriggers() {
        val span = slashSpanAt("note /pa", cursor = 8)
        assertEquals(5, span?.start)
        assertEquals("pa", span?.query)
    }

    @Test
    fun slashInsideWordDoesNotTrigger() {
        assertNull(slashSpanAt("https://example", cursor = 15))
        assertNull(slashSpanAt("a/b", cursor = 3))
    }

    @Test
    fun whitespaceInQueryDismisses() {
        assertNull(slashSpanAt("/to do", cursor = 6))
    }

    @Test
    fun cursorBeforeSlashDoesNotTrigger() {
        assertNull(slashSpanAt("/abc", cursor = 0))
    }

    // ---- filtering ----

    @Test
    fun emptyQueryListsEverything() {
        assertEquals(SlashCommandId.entries.size, filterSlashCommands("").size)
    }

    @Test
    fun queryFiltersByLabelAndAlias() {
        assertEquals(SlashCommandId.HEADING1, filterSlashCommands("h1").single().id)
        assertTrue(filterSlashCommands("to").any { it.id == SlashCommandId.TODO })
        assertTrue(filterSlashCommands("hr").any { it.id == SlashCommandId.DIVIDER })
        assertTrue(filterSlashCommands("zzz").isEmpty())
    }

    // ---- state + consume ----

    @Test
    fun updateTracksTriggerAndConsumeStripsIt() {
        val editor = BlockEditorState()
        val block = TextBlock()
        editor.blocks.add(block)
        editor.focusedBlockId = block.id
        block.state.setText("plan /div")
        block.state.selection = TextRange(9)

        editor.updateSlashMenu(block)
        assertEquals(block.id, editor.slashBlockId)
        assertEquals("div", editor.slashSpan?.query)

        editor.consumeSlash(block)
        assertNull(editor.slashBlockId)
        assertEquals("plan ", block.state.toText())
        assertEquals(TextRange(5), block.state.selection)
    }

    @Test
    fun codeBlocksNeverOpenTheMenu() {
        val editor = BlockEditorState()
        val block = TextBlock(kind = TextBlockKind.CODE)
        editor.blocks.add(block)
        editor.focusedBlockId = block.id
        block.state.setText("/usr/bin")
        block.state.selection = TextRange(8)

        editor.updateSlashMenu(block)
        assertNull(editor.slashBlockId)
    }

    @Test
    fun cursorMoveAwayDismisses() {
        val editor = BlockEditorState()
        val block = TextBlock()
        editor.blocks.add(block)
        editor.focusedBlockId = block.id
        block.state.setText("/he")
        block.state.selection = TextRange(3)
        editor.updateSlashMenu(block)
        assertEquals(block.id, editor.slashBlockId)

        block.state.selection = TextRange(0)
        editor.updateSlashMenu(block)
        assertNull(editor.slashBlockId)
    }

    @Test
    fun setKindConvertsWithoutToggle() {
        val editor = BlockEditorState()
        val block = TextBlock(kind = TextBlockKind.TODO, checked = true)
        editor.blocks.add(block)

        editor.setKind(block, TextBlockKind.HEADING1)
        assertEquals(TextBlockKind.HEADING1, block.kind)
        assertEquals(false, block.checked)

        // re-applying the same kind keeps it (slash semantics, not toolbar toggle)
        editor.setKind(block, TextBlockKind.HEADING1)
        assertEquals(TextBlockKind.HEADING1, block.kind)
    }
}

@file:OptIn(ExperimentalUuidApi::class)

/**
 * Lab prototype of the block-based editor: a note is an ordered list of blocks
 * (rich-text paragraphs, todos, lists, quotes, dividers, images, doodles)
 * instead of one text body. Purely in-memory — no persistence, hardcoded
 * sample content — so the editing feel can be validated before committing to a
 * schema migration.
 */
package io.ak1.paper.feature.note.editor

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private fun newId(): String = Uuid.random().toString()

/** Translucent so it reads on both light and dark surfaces. */
val HighlightStyle = SpanStyle(background = Color(0x66FFEB3B))

enum class TextBlockKind { PARAGRAPH, HEADING1, HEADING2, QUOTE, CODE, TODO, BULLET, NUMBERED }

private val TextBlockKind.isListKind: Boolean
    get() = this == TextBlockKind.TODO || this == TextBlockKind.BULLET || this == TextBlockKind.NUMBERED

const val MAX_INDENT = 2

sealed interface ProtoBlock {
    val id: String

    /**
     * Fractional sort key (see OrderKeys); empty until the persistence layer
     * assigns one, re-assigned when reordering invalidates it.
     */
    var orderKey: String
}

@Stable
class TextBlock(
    override val id: String = newId(),
    kind: TextBlockKind = TextBlockKind.PARAGRAPH,
    checked: Boolean = false,
    indent: Int = 0,
) : ProtoBlock {
    val state = RichTextState()
    val focusRequester = FocusRequester()
    var kind by mutableStateOf(kind)
    var checked by mutableStateOf(checked)
    var indent by mutableStateOf(indent)
    override var orderKey: String = ""
}

/** Media blocks share user-resizable width (fraction of the editor column). */
sealed interface MediaBlock : ProtoBlock {
    var widthFraction: Float
    var mediaId: String?
}

@Stable
class ImageBlock(override val id: String = newId()) : MediaBlock {
    var expanded by mutableStateOf(false)
    override var widthFraction by mutableStateOf(1f)
    override var mediaId: String? = null
    override var orderKey: String = ""
}

@Stable
class DoodleBlock(override val id: String = newId()) : MediaBlock {
    var selected by mutableStateOf(false)
    override var widthFraction by mutableStateOf(1f)
    override var mediaId: String? = null
    override var orderKey: String = ""
}

@Stable
class DividerBlock(override val id: String = newId()) : ProtoBlock {
    var selected by mutableStateOf(false)
    override var orderKey: String = ""
}

/**
 * A nested sub-page: tapping it opens [childNoteId] as its own note. [title]
 * is the child's cached display title. Both persist on the backing NoteBlock
 * (mediaId / markdown) — no new column, no payload migration.
 */
@Stable
class PageBlock(override val id: String = newId()) : ProtoBlock {
    var childNoteId: String? = null
    var title by mutableStateOf("")
    override var orderKey: String = ""
}

data class FocusRequest(val blockId: String, val cursor: Int)

/**
 * Rebuild this editor's content from an [AnnotatedString], preserving inline
 * span styles. RichTextState has no AnnotatedString setter, so content is
 * replayed as plain text plus range-scoped span styles. [plainText] carries
 * real '\n' paragraph breaks where [ann] holds the library's ' ' separators
 * (same indices, same length) — pass it whenever the source may be
 * multi-paragraph (code blocks), or line structure flattens to spaces.
 */
internal fun RichTextState.setFromAnnotated(
    ann: AnnotatedString,
    selection: TextRange = TextRange(ann.length),
    plainText: String = ann.text,
) {
    setText(plainText)
    ann.spanStyles.forEach { span ->
        if (span.start < span.end) addSpanStyle(span.item, TextRange(span.start, span.end))
    }
    this.selection = TextRange(
        selection.min.coerceIn(0, ann.length),
        selection.max.coerceIn(0, ann.length),
    )
}

@Stable
class BlockEditorState {

    val blocks = mutableStateListOf<ProtoBlock>()

    /** One-shot focus handoff, consumed by the matching block's composable. */
    var focusRequest by mutableStateOf<FocusRequest?>(null)

    /** Last text block that held focus; toolbar actions target it. */
    var focusedBlockId by mutableStateOf<String?>(null)

    val focusedTextBlock: TextBlock?
        get() = blocks.firstOrNull { it.id == focusedBlockId } as? TextBlock

    private fun indexOf(block: ProtoBlock) = blocks.indexOfFirst { it.id == block.id }

    // -----------------------------------------------------------------------
    // Persistence hooks. Structural changes (anything beyond typing) should
    // save immediately; plain typing is debounced by the owner.
    // -----------------------------------------------------------------------

    var onStructuralChange: (() -> Unit)? = null
    var onTextChanged: ((TextBlock) -> Unit)? = null

    /** Also called by the UI at gesture end (drag-reorder, width resize). */
    fun notifyStructuralChange() {
        onStructuralChange?.invoke()
    }

    fun textEdited(block: TextBlock) {
        recordTypingMarker(block)
        onTextChanged?.invoke(block)
    }

    // -----------------------------------------------------------------------
    // Unified undo. Two kinds of history cooperate:
    //  - structural snapshots (splits, merges, conversions, reorder, checkbox/
    //    indent, deletes) captured here before every mutation;
    //  - typing/formatting bursts, kept in each block's own RichTextState
    //    history (which coalesces and preserves spans+selection).
    // A timeline of markers orders them, so one undo entry point replays both
    // kinds most-recent-first. Markers can go stale (structural ops clear a
    // block's text history) — undo just pops past them.
    // -----------------------------------------------------------------------

    private class TextSnap(
        val kind: TextBlockKind,
        val checked: Boolean,
        val indent: Int,
        val ann: AnnotatedString,
        val plain: String,
        val selection: TextRange,
    )

    private class Snapshot(
        val order: List<ProtoBlock>,
        val text: Map<String, TextSnap>,
        val width: Map<String, Float>,
    )

    private sealed interface UndoEntry
    private class StructuralEntry(val snapshot: Snapshot) : UndoEntry
    private class TypingEntry(val blockId: String) : UndoEntry

    private val undoTimeline = mutableStateListOf<UndoEntry>()

    val canUndo: Boolean
        get() = undoTimeline.isNotEmpty()

    /**
     * Marks "the latest action was typing in [block]" — consecutive edits in
     * the same block share one marker (the block's own history coalesces the
     * burst boundaries).
     */
    fun recordTypingMarker(block: TextBlock) {
        if ((undoTimeline.lastOrNull() as? TypingEntry)?.blockId == block.id) return
        undoTimeline.add(TypingEntry(block.id))
        trimTimeline()
    }

    private fun trimTimeline() {
        while (undoTimeline.size > 100) undoTimeline.removeAt(0)
    }

    /**
     * [patchId]/[patchAnn] override one block's captured text — used when the
     * triggering characters (an IME newline, a markdown prefix) are already in
     * the editor and must not be part of the restored state, where they would
     * instantly re-fire the trigger.
     */
    fun recordSnapshot(
        patchId: String? = null,
        patchAnn: AnnotatedString? = null,
        patchSelection: TextRange = TextRange.Zero,
        patchPlain: String? = null,
    ) {
        val text = blocks.filterIsInstance<TextBlock>().associate { block ->
            block.id to if (block.id == patchId && patchAnn != null) {
                TextSnap(block.kind, block.checked, block.indent, patchAnn, patchPlain ?: patchAnn.text, patchSelection)
            } else {
                TextSnap(
                    block.kind, block.checked, block.indent,
                    block.state.annotatedString, block.state.toText(), block.state.selection,
                )
            }
        }
        val width = blocks.filterIsInstance<MediaBlock>().associate { it.id to it.widthFraction }
        undoTimeline.add(StructuralEntry(Snapshot(blocks.toList(), text, width)))
        trimTimeline()
    }

    fun undo() {
        while (true) {
            when (val entry = undoTimeline.removeLastOrNull() ?: return) {
                is TypingEntry -> {
                    val block = blocks.firstOrNull { it.id == entry.blockId } as? TextBlock
                    if (block == null || !block.state.history.canUndo) continue // stale marker
                    block.state.history.undo()
                    // more coalesced bursts may remain behind this marker
                    if (block.state.history.canUndo) undoTimeline.add(entry)
                    focusRequest = FocusRequest(block.id, block.state.selection.min)
                    notifyStructuralChange()
                    return
                }
                is StructuralEntry -> {
                    restore(entry.snapshot)
                    notifyStructuralChange()
                    return
                }
            }
        }
    }

    private fun restore(snap: Snapshot) {
        blocks.clear()
        blocks.addAll(snap.order)
        snap.order.forEach { block ->
            when (block) {
                is TextBlock -> snap.text[block.id]?.let { s ->
                    block.kind = s.kind
                    block.checked = s.checked
                    block.indent = s.indent
                    if (block.state.annotatedString != s.ann) {
                        block.state.setFromAnnotated(s.ann, s.selection, s.plain)
                    }
                }
                is MediaBlock -> snap.width[block.id]?.let { block.widthFraction = it }
                else -> {}
            }
        }
    }

    // -----------------------------------------------------------------------
    // Structure edits
    // -----------------------------------------------------------------------

    /** Enter via hardware/desktop key event: split at the cursor. */
    fun splitAtCursor(block: TextBlock) {
        recordSnapshot()
        val ann = block.state.annotatedString
        if (escapeIfEmptyListItem(block, ann)) {
            notifyStructuralChange()
            return
        }
        val plain = block.state.toText()
        val cursor = block.state.selection.min.coerceIn(0, ann.length)
        applySplit(
            block,
            head = ann.subSequence(0, cursor),
            tail = ann.subSequence(cursor, ann.length),
            headPlain = plain.substring(0, cursor.coerceAtMost(plain.length)),
            tailPlain = plain.substring(cursor.coerceAtMost(plain.length)),
        )
    }

    /**
     * Enter via soft keyboard (and pasted newlines) arrive as an internal
     * paragraph break — RichTextState stores paragraphs and exposes the break
     * as '\n' only through [RichTextState.toText]; in [RichTextState.annotatedString]
     * the same index holds a ' ' separator. Our blocks never use the library's
     * list prefixes, so the two strings stay index-aligned: detection runs on
     * toText(), span-preserving splits run on annotatedString.
     */
    fun handleNewlineInserted(block: TextBlock) {
        val plain = block.state.toText()
        val newline = plain.indexOf('\n')
        if (newline < 0) return
        if (block.kind == TextBlockKind.CODE) {
            handleCodeNewlines(block, plain)
            return
        }
        val ann = block.state.annotatedString
        val head = ann.subSequence(0, newline.coerceAtMost(ann.length))
        val tail = ann.subSequence((newline + 1).coerceAtMost(ann.length), ann.length)
        val headPlain = plain.substring(0, newline)
        val tailPlain = plain.substring(newline + 1)
        // Snapshot the pre-split text without the already-typed newline.
        recordSnapshot(
            patchId = block.id,
            patchAnn = head + tail,
            patchSelection = TextRange(newline),
            patchPlain = headPlain + tailPlain,
        )
        if (plain == "\n" && escapeIfEmptyListItem(block, AnnotatedString(""))) {
            notifyStructuralChange()
            return
        }
        applySplit(block, head, tail, headPlain, tailPlain)
    }

    /**
     * Newlines are content inside a code block. Enter on an empty block
     * escapes to a paragraph; double-Enter at the end exits below the block.
     */
    private fun handleCodeNewlines(block: TextBlock, plain: String) {
        if (plain == "\n") {
            recordSnapshot(patchId = block.id, patchAnn = AnnotatedString(""))
            block.state.setText("")
            block.kind = TextBlockKind.PARAGRAPH
            notifyStructuralChange()
            return
        }
        val ann = block.state.annotatedString
        val selection = block.state.selection
        if (plain.endsWith("\n\n") && selection.collapsed && selection.min == ann.length) {
            val trimmed = ann.subSequence(0, ann.length - 2)
            val trimmedPlain = plain.substring(0, plain.length - 2)
            recordSnapshot(patchId = block.id, patchAnn = trimmed, patchPlain = trimmedPlain)
            block.state.setFromAnnotated(trimmed, plainText = trimmedPlain)
            val next = TextBlock()
            blocks.add(indexOf(block) + 1, next)
            focusRequest = FocusRequest(next.id, 0)
            notifyStructuralChange()
        }
    }

    /** Enter on an empty todo/list/quote item escapes back to a paragraph. */
    private fun escapeIfEmptyListItem(block: TextBlock, ann: AnnotatedString): Boolean {
        if (ann.text.isNotEmpty() || block.kind == TextBlockKind.PARAGRAPH) return false
        if (block.state.annotatedString.text.isNotEmpty()) block.state.setText("")
        block.kind = TextBlockKind.PARAGRAPH
        block.checked = false
        block.indent = 0
        return true
    }

    private fun applySplit(
        block: TextBlock,
        head: AnnotatedString,
        tail: AnnotatedString,
        headPlain: String = head.text,
        tailPlain: String = tail.text,
    ) {
        block.state.setFromAnnotated(head, plainText = headPlain)
        val next = TextBlock(kind = continuationKind(block.kind), indent = block.indent)
        next.state.setFromAnnotated(tail, TextRange.Zero, plainText = tailPlain)
        blocks.add(indexOf(block) + 1, next)
        focusRequest = FocusRequest(next.id, 0)
        notifyStructuralChange()
    }

    // Headings end at Enter; todos, lists and quotes continue onto the next item.
    private fun continuationKind(kind: TextBlockKind) = when (kind) {
        TextBlockKind.HEADING1, TextBlockKind.HEADING2 -> TextBlockKind.PARAGRAPH
        else -> kind
    }

    /**
     * Backspace at position 0. First demotes a structured block back to a
     * paragraph; a paragraph merges its text into the previous text block, or
     * removes a preceding divider/media block. Returns true when consumed.
     */
    fun mergeWithPrevious(block: TextBlock): Boolean {
        if (block.kind != TextBlockKind.PARAGRAPH) {
            recordSnapshot()
            block.kind = TextBlockKind.PARAGRAPH
            block.checked = false
            block.indent = 0
            notifyStructuralChange()
            return true
        }
        val index = indexOf(block)
        if (index <= 0) return false
        recordSnapshot()
        when (val previous = blocks[index - 1]) {
            is TextBlock -> {
                val prevAnn = previous.state.annotatedString
                previous.state.setFromAnnotated(
                    prevAnn + block.state.annotatedString,
                    TextRange(prevAnn.length),
                    plainText = previous.state.toText() + block.state.toText(),
                )
                blocks.removeAt(index)
                focusRequest = FocusRequest(previous.id, prevAnn.length)
            }
            else -> blocks.removeAt(index - 1)
        }
        notifyStructuralChange()
        return true
    }

    // Typing these at the start of a paragraph converts it, Notion-style.
    // Ordered so longer prefixes win over their one-char parents ("## " vs "# ").
    private val shortcuts = listOf(
        "[x] " to TextBlockKind.TODO,
        "[] " to TextBlockKind.TODO,
        "- " to TextBlockKind.BULLET,
        "* " to TextBlockKind.BULLET,
        "1. " to TextBlockKind.NUMBERED,
        "## " to TextBlockKind.HEADING2,
        "# " to TextBlockKind.HEADING1,
        "> " to TextBlockKind.QUOTE,
        "``` " to TextBlockKind.CODE,
        "```\n" to TextBlockKind.CODE,
    )

    fun maybeApplyShortcut(block: TextBlock) {
        if (block.kind != TextBlockKind.PARAGRAPH) return
        val ann = block.state.annotatedString
        // toText so "```\n" (triple-backtick + Enter) matches: the Enter is a
        // paragraph break, visible only in the plain text.
        val plain = block.state.toText()

        if (plain.startsWith("--- ")) {
            val rest = ann.subSequence(4, ann.length)
            recordSnapshot(patchId = block.id, patchAnn = rest, patchPlain = plain.substring(4))
            block.state.setFromAnnotated(rest, TextRange.Zero, plainText = plain.substring(4))
            blocks.add(indexOf(block), DividerBlock())
            focusRequest = FocusRequest(block.id, 0)
            notifyStructuralChange()
            return
        }

        val (prefix, kind) = shortcuts.firstOrNull { plain.startsWith(it.first) } ?: return
        val rest = ann.subSequence(prefix.length, ann.length)
        val restPlain = plain.substring(prefix.length)
        recordSnapshot(patchId = block.id, patchAnn = rest, patchPlain = restPlain)
        block.state.setFromAnnotated(rest, TextRange.Zero, plainText = restPlain)
        block.kind = kind
        block.checked = prefix == "[x] "
        notifyStructuralChange()
    }

    // -----------------------------------------------------------------------
    // Slash (/) command menu. The trigger lives in the focused block's text;
    // this state only mirrors it so the popup and key handling can react.
    // -----------------------------------------------------------------------

    var slashBlockId by mutableStateOf<String?>(null)
        private set
    var slashSpan by mutableStateOf<SlashSpan?>(null)
        private set

    /** Keyboard highlight index into the filtered command list. */
    var slashSelection by mutableStateOf(0)

    /** Re-evaluate the trigger for [block]; call on text or cursor change. */
    fun updateSlashMenu(block: TextBlock) {
        // Code blocks keep '/' as content (paths, comments) — no menu there.
        if (focusedBlockId != block.id || block.kind == TextBlockKind.CODE) {
            if (slashBlockId == block.id) dismissSlashMenu()
            return
        }
        val selection = block.state.selection
        val span = if (selection.collapsed) slashSpanAt(block.state.toText(), selection.min) else null
        if (span == null) {
            if (slashBlockId == block.id) dismissSlashMenu()
            return
        }
        if (slashBlockId != block.id || slashSpan?.start != span.start) slashSelection = 0
        slashBlockId = block.id
        slashSpan = span
    }

    fun dismissSlashMenu() {
        slashBlockId = null
        slashSpan = null
        slashSelection = 0
    }

    /**
     * Strip the "/query" trigger text from [block] (cursor lands where the
     * slash was). The undo snapshot captures the stripped text so undo can't
     * re-open the menu — same pattern as [maybeApplyShortcut].
     */
    fun consumeSlash(block: TextBlock) {
        val span = slashSpan.takeIf { slashBlockId == block.id } ?: return
        dismissSlashMenu()
        val ann = block.state.annotatedString
        val plain = block.state.toText()
        val end = block.state.selection.min.coerceIn(span.start, plain.length)
        val newAnn = ann.subSequence(0, span.start.coerceAtMost(ann.length)) +
            ann.subSequence(end.coerceAtMost(ann.length), ann.length)
        val newPlain = plain.substring(0, span.start) + plain.substring(end)
        recordSnapshot(
            patchId = block.id,
            patchAnn = newAnn,
            patchSelection = TextRange(span.start),
            patchPlain = newPlain,
        )
        block.state.setFromAnnotated(newAnn, TextRange(span.start), plainText = newPlain)
    }

    /** Slash-menu conversion: sets [kind] outright (no toolbar toggle). */
    fun setKind(block: TextBlock, kind: TextBlockKind) {
        recordSnapshot()
        block.kind = kind
        if (kind != TextBlockKind.TODO) block.checked = false
        if (!kind.isListKind) block.indent = 0
        focusRequest = FocusRequest(block.id, block.state.selection.min)
        notifyStructuralChange()
    }

    /** Toolbar conversion; re-applying the active kind toggles back to paragraph. */
    fun convertFocused(kind: TextBlockKind) {
        val block = focusedTextBlock ?: return
        recordSnapshot()
        block.kind = if (block.kind == kind) TextBlockKind.PARAGRAPH else kind
        if (block.kind != TextBlockKind.TODO) block.checked = false
        if (!block.kind.isListKind) block.indent = 0
        focusRequest = FocusRequest(block.id, block.state.selection.min)
        notifyStructuralChange()
    }

    fun toggleTodo(block: TextBlock) {
        recordSnapshot()
        block.checked = !block.checked
        notifyStructuralChange()
    }

    /** Tab / Shift-Tab (or toolbar) indentation for todo/bullet/numbered items. */
    fun changeIndent(block: TextBlock, delta: Int): Boolean {
        if (!block.kind.isListKind) return false
        val next = (block.indent + delta).coerceIn(0, MAX_INDENT)
        if (next == block.indent) return false
        recordSnapshot()
        block.indent = next
        notifyStructuralChange()
        return true
    }

    /**
     * Tap on empty editor space: cursor to the tail of the document. A note
     * ending in media/divider gets a fresh paragraph so there is always a
     * place to type after a trailing doodle or image.
     */
    fun focusTail() {
        val last = blocks.lastOrNull()
        if (last is TextBlock) {
            focusRequest = FocusRequest(last.id, last.state.annotatedString.length)
            return
        }
        recordSnapshot()
        val block = TextBlock()
        blocks.add(block)
        focusRequest = FocusRequest(block.id, 0)
        notifyStructuralChange()
    }

    /** Insert a divider/media block after the focused block (or at the end). */
    fun insertAfterFocused(block: ProtoBlock) {
        recordSnapshot()
        val anchor = focusedTextBlock?.let { indexOf(it) } ?: blocks.lastIndex
        blocks.add(anchor + 1, block)
        notifyStructuralChange()
    }

    /** Insert [newBlocks] at [index] as one undoable structural change. */
    fun insertBlocksAt(index: Int, newBlocks: List<ProtoBlock>) {
        if (newBlocks.isEmpty()) return
        recordSnapshot()
        blocks.addAll(index.coerceIn(0, blocks.size), newBlocks)
        notifyStructuralChange()
    }

    fun removeBlock(block: ProtoBlock) {
        val index = indexOf(block)
        if (index < 0) return
        recordSnapshot()
        blocks.removeAt(index)
        notifyStructuralChange()
    }

    /** Reorder without snapshotting — the drag gesture snapshots once at start. */
    fun moveBlock(from: Int, to: Int) {
        if (from == to || from !in blocks.indices || to !in blocks.indices) return
        blocks.add(to, blocks.removeAt(from))
    }

    /**
     * Display numbers for ordered items: consecutive NUMBERED runs count up
     * per indent level; deeper levels restart, non-list blocks reset the runs.
     */
    fun orderedNumbers(): Map<String, Int> {
        val numbers = mutableMapOf<String, Int>()
        val counters = mutableMapOf<Int, Int>()
        blocks.forEach { block ->
            if (block is TextBlock && block.kind == TextBlockKind.NUMBERED) {
                val n = (counters[block.indent] ?: 0) + 1
                counters[block.indent] = n
                counters.keys.filter { it > block.indent }.forEach { counters[it] = 0 }
                numbers[block.id] = n
            } else if (block is TextBlock && block.kind.isListKind) {
                // other list items keep outer numbering alive at shallower levels
                counters.keys.filter { it >= block.indent }.forEach { counters[it] = 0 }
            } else {
                counters.clear()
            }
        }
        return numbers
    }
}

/** Hardcoded demo note exercising every block type and span style. */
fun sampleBlocks(): List<ProtoBlock> = buildList {
    add(TextBlock(kind = TextBlockKind.HEADING1).apply { state.setText("Weekend trip — Gokarna") })
    add(
        TextBlock().apply {
            state.setMarkdown(
                "Rough plan, **edit freely** — _everything here_ is a real block. " +
                    "~~Flights~~ Train tickets booked on [IRCTC](https://www.irctc.co.in).",
            )
        },
    )
    add(DividerBlock())
    add(TextBlock(kind = TextBlockKind.HEADING2).apply { state.setText("Todos") })
    add(TextBlock(kind = TextBlockKind.TODO, checked = true).apply { state.setText("Book homestay") })
    add(TextBlock(kind = TextBlockKind.TODO).apply { state.setText("Carry power bank") })
    add(TextBlock(kind = TextBlockKind.TODO).apply { state.setText("Download offline maps") })
    add(TextBlock(kind = TextBlockKind.BULLET).apply { state.setText("Beach trek gear") })
    add(TextBlock(kind = TextBlockKind.BULLET, indent = 1).apply { state.setText("Sunscreen, caps") })
    add(TextBlock(kind = TextBlockKind.BULLET, indent = 1).apply { state.setText("Flip-flops") })
    add(TextBlock(kind = TextBlockKind.HEADING2).apply { state.setText("Itinerary") })
    add(TextBlock(kind = TextBlockKind.NUMBERED).apply { state.setText("Leave Friday 6 pm") })
    add(TextBlock(kind = TextBlockKind.NUMBERED).apply { state.setText("Reach by midnight, crash early") })
    add(TextBlock(kind = TextBlockKind.NUMBERED).apply { state.setText("Sunrise at Om Beach") })
    add(
        TextBlock(kind = TextBlockKind.QUOTE).apply {
            state.setText("The sea, once it casts its spell, holds one in its net of wonder forever.")
        },
    )
    add(
        TextBlock(kind = TextBlockKind.CODE).apply {
            state.setText("val dirty = note.blocks.filter { it.pendingSync }\nsyncEngine.push(dirty)")
        },
    )
    add(ImageBlock())
    add(
        TextBlock().apply {
            state.setMarkdown("Every element is a live composable — this line has a highlight and `inline code`.")
            val text = state.annotatedString.text
            val start = text.indexOf("highlight")
            if (start >= 0) state.addSpanStyle(HighlightStyle, TextRange(start, start + "highlight".length))
        },
    )
    add(DoodleBlock())
}

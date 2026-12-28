@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.feature.note.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ak1.paper.domain.ai.AiMessage
import io.ak1.paper.domain.ai.AiQuotaExceededException
import io.ak1.paper.domain.ai.AiService
import io.ak1.paper.domain.ai.AiTier
import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.model.getUriList
import io.ak1.paper.domain.repository.BlocksRepository
import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.domain.repository.ImageRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import io.ak1.paper.domain.repository.VersionsRepository
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import io.ak1.paper.domain.util.OrderKeys
import io.ak1.paper.feature.note.AUTOSAVE_DEBOUNCE_MS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The Labs entry edits this fixed note; real notes plug in at integration.
 * A valid UUID because server-side ids are UUID-typed — a non-UUID id would
 * fail the whole sync batch (the suffix reads "bloc").
 */
const val BLOCK_LAB_NOTE_ID = "00000000-0000-4000-8000-00000000b10c"

/**
 * Resolved rendering info for a media block's [MediaBlock.mediaId].
 * [rawText] carries a doodle's stroke data so blocks can render strokes
 * directly when the local PNG doesn't exist yet (fresh sync arrival).
 */
data class MediaRef(val uri: String, val isDoodle: Boolean, val rawText: String? = null)

/** AI transform flow: pick → loading → preview (insert/discard) or failure. */
sealed interface AiUiState {
    data object Idle : AiUiState
    data class Loading(val kind: AiTransformKind) : AiUiState
    data class Preview(val kind: AiTransformKind, val text: String) : AiUiState
    data class Failure(val kind: AiTransformKind, val message: String, val quota: Boolean) : AiUiState
}

/**
 * DB-backed owner of a [BlockEditorState]. Content loads once into the editor
 * (the editor is the sole writer while open — remote changes landing mid-edit
 * are not merged in, same policy as the legacy NoteScreen). Writes flow out as
 * per-block diffs: structural changes persist immediately, typing after
 * [AUTOSAVE_DEBOUNCE_MS].
 *
 * Media stays reactive even though text doesn't: doodles/images are created by
 * their own screens (drawbox, capture), so the note's media lists are observed
 * and any media row never seen as a block gets adopted as a new media block —
 * which is also how media added by the legacy editor shows up here.
 */
class BlockEditorViewModel(
    val noteId: String,
    /** Folder a brand-new note's row is created in; existing notes keep theirs. */
    private val defaultFolderId: String,
    private val seedSampleIfEmpty: Boolean,
    private val blocksRepository: BlocksRepository,
    private val notesRepository: NotesRepository,
    private val doodlesRepository: DoodlesRepository,
    private val imageRepository: ImageRepository,
    private val undoableDeletion: UndoableNoteDeletion,
    private val aiService: AiService,
    private val versionsRepository: VersionsRepository,
) : ViewModel() {

    val editor = BlockEditorState()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** Gates all AI chrome; always false with the open-source NoOp service. */
    val aiAvailable: StateFlow<Boolean> = aiService.available
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    /** mediaId → uri/kind for rendering image and doodle blocks. */
    private val _media = MutableStateFlow<Map<String, MediaRef>>(emptyMap())
    val media: StateFlow<Map<String, MediaRef>> = _media.asStateFlow()

    private var noteSnapshot: NoteWithDoodleAndImage? = null

    /** Last persisted content per blockId — the diff baseline. */
    private var lastSaved = mapOf<String, NoteBlock>()

    /** Last description written back to the note row (legacy compatibility). */
    private var lastDerived: String? = null

    /** This note's parent (if it is a sub-page), preserved across write-backs. */
    private var parentNoteId: String? = null

    /** The parent page's title — non-null only when this note is a sub-page. */
    private val _parentTitle = MutableStateFlow<String?>(null)
    val parentTitle: StateFlow<String?> = _parentTitle.asStateFlow()

    /** Set once the note is deleted/discarded — no further persists may run. */
    private var noteDeleted = false

    // Persistence outlives the ViewModel just long enough to flush the final
    // diff when the screen closes (each repository op is NonCancellable, but
    // the diff itself must also run whole). Main-dispatched because mapping
    // reads RichTextState.
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val persistMutex = Mutex()
    private var typingJob: Job? = null

    init {
        viewModelScope.launch {
            blocksRepository.ensureBlocks(noteId)
            notesRepository.getNote(noteId)?.note?.let {
                lastDerived = it.description
                parentNoteId = it.parentNoteId
            }
            // Sub-page: resolve the parent's title once for the breadcrumb.
            parentNoteId?.let { pid ->
                val parent = notesRepository.getNote(pid)?.note
                _parentTitle.value = pageTitleOf(parent?.description.orEmpty()).ifBlank { "Untitled" }
            }
            val stored = blocksRepository.getBlocks(noteId)
            lastSaved = stored.associateBy { it.blockId }
            editor.blocks.addAll(stored.map { it.toProto() })
            if (editor.blocks.isEmpty()) {
                if (seedSampleIfEmpty) editor.blocks.addAll(sampleBlocks()) else editor.blocks.add(TextBlock())
                persistSoon()
            }
            editor.onStructuralChange = { persistSoon() }
            editor.onTextChanged = { scheduleTypingSave() }
            _loading.value = false

            // A brand-new note opens ready to type (parity with the legacy editor).
            (editor.blocks.singleOrNull() as? TextBlock)
                ?.takeIf { it.state.annotatedString.text.isEmpty() }
                ?.let { editor.focusRequest = FocusRequest(it.id, 0) }

            notesRepository.getNoteByFlow(noteId).collect { note ->
                noteSnapshot = note
                note?.note?.parentNoteId?.let { parentNoteId = it }
                _media.value = buildMap {
                    note?.doodleList?.forEach {
                        put(it.doodleId, MediaRef(it.uri, isDoodle = true, rawText = it.rawText))
                    }
                    note?.imageList?.forEach { put(it.imageId, MediaRef(it.uri, isDoodle = false)) }
                }
                adoptUnlinkedMedia(note)
            }
        }
    }

    /** Index into the note's media pager for the existing PreviewScreen. */
    fun previewIndexOf(mediaId: String): Int =
        noteSnapshot?.getUriList()?.indexOfFirst { it.id == mediaId } ?: -1

    private suspend fun adoptUnlinkedMedia(note: NoteWithDoodleAndImage?) {
        if (note == null) return
        val known = blocksRepository.getAllBlocksIncludingDeleted(noteId).mapNotNull { it.mediaId }.toSet() +
            editor.blocks.filterIsInstance<MediaBlock>().mapNotNull { it.mediaId }
        val adopted = unlinkedMediaBlocks(note, known)
        if (adopted.isEmpty()) return
        editor.blocks.addAll(adopted)
        persistSoon()
    }

    private fun scheduleTypingSave() {
        typingJob?.cancel()
        typingJob = viewModelScope.launch {
            delay(AUTOSAVE_DEBOUNCE_MS)
            persist()
        }
    }

    private fun persistSoon() {
        persistScope.launch { persist() }
    }

    /**
     * User-initiated "Save version": persist pending edits first so the
     * snapshot sees them (persistScope is single-threaded Main, so the two
     * steps inside one coroutine can't interleave with other persists).
     */
    fun saveVersion(name: String?) {
        typingJob?.cancel()
        persistScope.launch {
            persist()
            versionsRepository.capture(noteId, name)
        }
    }

    /**
     * Exit path: persist everything, or silently discard a note that ended up
     * empty (no media, all text blank) — same policy as the legacy editor.
     */
    fun flush() {
        typingJob?.cancel()
        val discard = !loading.value && editorIsEmpty()
        persistScope.launch {
            if (discard) discardNote() else persist()
        }
    }

    private fun editorIsEmpty(): Boolean = editor.blocks.none { block ->
        when (block) {
            is TextBlock -> block.state.annotatedString.text.isNotBlank()
            is MediaBlock -> true
            is PageBlock -> true
            is DividerBlock -> false
        }
    }

    private suspend fun discardNote() = persistMutex.withLock {
        if (noteDeleted) return@withLock
        noteDeleted = true
        // cascades media and blocks; a note row that never existed is a no-op
        notesRepository.delete(noteId)
    }

    /** User-initiated delete — undoable via the home screen snackbar. */
    fun deleteNote(onDone: () -> Unit) {
        typingJob?.cancel()
        persistScope.launch {
            persistMutex.withLock { noteDeleted = true }
            val note = noteSnapshot ?: notesRepository.getNote(noteId)
            if (note != null) {
                undoableDeletion.delete(note)
            } else {
                blocksRepository.deleteAllForNote(noteId)
            }
            onDone()
        }
    }

    private suspend fun persist() = persistMutex.withLock {
        if (noteDeleted) return@withLock
        val current = editor.blocks.toList()
        normalizeOrderKeys(current)
        val domain = current.map { it.toDomain(noteId, lastSaved[it.id]?.createdOn) }
        val currentIds = domain.mapTo(mutableSetOf()) { it.blockId }

        val changed = domain.filter { block -> lastSaved[block.blockId]?.sameContent(block) != true }
        val removed = lastSaved.keys - currentIds

        if (changed.isNotEmpty()) blocksRepository.saveAll(changed)
        removed.forEach { id ->
            val old = lastSaved[id]
            blocksRepository.delete(id)
            // a removed media block takes its media row with it
            when (old?.type) {
                BlockType.DOODLE -> old.mediaId?.let { doodlesRepository.deleteDoodleById(it) }
                BlockType.IMAGE -> old.mediaId?.let { imageRepository.deleteImageById(it) }
                else -> {}
            }
        }

        lastSaved = domain.associateBy { it.blockId }
        writeBackDescription(current)
    }

    /**
     * Blocks are the source of truth; the note row's `description` is written
     * back as a derived artifact so home previews, search, and devices still
     * on the legacy editor keep working (and keep syncing) unchanged.
     */
    private suspend fun writeBackDescription(blocks: List<ProtoBlock>) {
        val derived = derivedDescription(blocks)
        if (derived == lastDerived) return
        if (derived.isBlank() && noteSnapshot == null) return // nothing worth a note row yet
        val existing = noteSnapshot?.note
        notesRepository.create(
            Note(
                noteId = noteId,
                folderId = existing?.folderId ?: defaultFolderId,
                description = derived,
                // Preserve the hierarchy: rebuilding the row from scratch would
                // otherwise null out a sub-page's parent on every text save.
                parentNoteId = existing?.parentNoteId ?: parentNoteId,
                createdOn = existing?.createdOn ?: Clock.System.now().toEpochMilliseconds(),
                updatedOn = Clock.System.now().toEpochMilliseconds(),
            ),
        )
        lastDerived = derived
    }

    /**
     * Create a sub-page: a child note parented to this one (inheriting the
     * folder), plus a PAGE block that opens it. Returns the child id so the
     * caller can navigate in. The parent row is materialised first so the
     * block always references a note that exists.
     */
    suspend fun createPage(): String {
        val folder = noteSnapshot?.note?.folderId ?: defaultFolderId
        if (noteSnapshot?.note == null) {
            notesRepository.create(
                Note(noteId = noteId, folderId = folder, description = "", parentNoteId = parentNoteId),
            )
        }
        val child = Note(folderId = folder, description = "", parentNoteId = noteId)
        notesRepository.create(child)
        editor.insertAfterFocused(PageBlock().also { it.childNoteId = child.noteId })
        return child.noteId
    }

    /** Direct sub-pages of [childNoteId] — drives the keep/delete delete prompt. */
    suspend fun subPageCount(childNoteId: String): Int =
        notesRepository.childNoteIds(childNoteId).size

    /**
     * Remove a page block and dispose of the child note. [keepChildren] promotes
     * the child's own sub-pages to root notes before deleting it; otherwise the
     * whole subtree is deleted.
     */
    fun deletePage(block: PageBlock, keepChildren: Boolean) {
        val childId = block.childNoteId
        editor.removeBlock(block)
        if (childId == null) return
        persistScope.launch {
            if (keepChildren) {
                notesRepository.reparentChildrenToRoot(childId)
                notesRepository.delete(childId)
            } else {
                notesRepository.deleteSubtree(childId)
            }
        }
    }

    // -----------------------------------------------------------------------
    // AI transforms: one FAST completion over the note's derived markdown,
    // previewed in a sheet, applied as real (undoable) blocks on confirm.
    // -----------------------------------------------------------------------

    fun runAiTransform(kind: AiTransformKind) {
        val markdown = derivedDescription(editor.blocks.toList())
        if (markdown.isBlank()) {
            _aiState.value = AiUiState.Failure(kind, "Nothing to work with yet — write something first", quota = false)
            return
        }
        _aiState.value = AiUiState.Loading(kind)
        viewModelScope.launch {
            runCatching {
                aiService.complete(
                    tier = AiTier.FAST,
                    system = systemPromptFor(kind),
                    messages = listOf(AiMessage("user", markdown)),
                    maxTokens = maxTokensFor(kind),
                )
            }.onSuccess { text ->
                val trimmed = text.trim()
                _aiState.value = when {
                    kind == AiTransformKind.ACTION_ITEMS && parseActionItems(trimmed).isEmpty() ->
                        AiUiState.Failure(kind, "No action items found in this note", quota = false)
                    trimmed.isEmpty() -> AiUiState.Failure(kind, "The model returned nothing — try again", quota = false)
                    else -> AiUiState.Preview(kind, trimmed)
                }
            }.onFailure { e ->
                val quota = e is AiQuotaExceededException
                _aiState.value = AiUiState.Failure(
                    kind = kind,
                    message = if (quota) "Daily AI allowance used up — add your own key in Settings" else "AI request failed — try again",
                    quota = quota,
                )
            }
        }
    }

    /** Confirmed preview → blocks. Each apply is a single undo entry. */
    fun applyAiResult() {
        val preview = _aiState.value as? AiUiState.Preview ?: return
        when (preview.kind) {
            AiTransformKind.SUMMARIZE -> {
                val quoteBlocks = summaryLines(preview.text).map { line ->
                    TextBlock(kind = TextBlockKind.QUOTE).apply { state.setMarkdown(line) }
                }
                // Below a leading title, above everything else.
                val index = if ((editor.blocks.firstOrNull() as? TextBlock)?.kind == TextBlockKind.HEADING1) 1 else 0
                editor.insertBlocksAt(index, quoteBlocks)
            }
            AiTransformKind.ACTION_ITEMS -> {
                val todos = parseActionItems(preview.text).map { item ->
                    TextBlock(kind = TextBlockKind.TODO).apply { state.setMarkdown(item) }
                }
                editor.insertBlocksAt(editor.blocks.size, todos)
            }
            AiTransformKind.TITLE -> {
                val title = cleanTitle(preview.text)
                val first = editor.blocks.firstOrNull() as? TextBlock
                if (first?.kind == TextBlockKind.HEADING1) {
                    editor.recordSnapshot()
                    first.state.setMarkdown(title)
                    editor.notifyStructuralChange()
                } else {
                    editor.insertBlocksAt(
                        0,
                        listOf(TextBlock(kind = TextBlockKind.HEADING1).apply { state.setMarkdown(title) }),
                    )
                }
            }
        }
        _aiState.value = AiUiState.Idle
    }

    fun dismissAi() {
        _aiState.value = AiUiState.Idle
    }

    /** Refresh cached page titles from the child notes (they may have changed). */
    fun refreshPageTitles() {
        viewModelScope.launch {
            val pages = editor.blocks.filterIsInstance<PageBlock>()
            if (pages.isEmpty()) return@launch
            var changed = false
            pages.forEach { page ->
                val child = page.childNoteId?.let { notesRepository.getNote(it) }
                val title = pageTitleOf(child?.note?.description.orEmpty())
                if (title != page.title) {
                    page.title = title
                    changed = true
                }
            }
            if (changed) persistSoon()
        }
    }

    override fun onCleared() {
        typingJob?.cancel()
        persistScope.launch { persist() }.invokeOnCompletion { persistScope.cancel() }
    }
}

/** First non-blank line of a note's description, stripped of block markers. */
internal fun pageTitleOf(description: String): String {
    val line = description.lineSequence().map { it.trim() }.firstOrNull { it.isNotBlank() } ?: return ""
    return line.trimStart('#', '>', '-', '*', ' ')
        .removePrefix("[x]").removePrefix("[ ]").removePrefix("1.")
        .trim()
}

/** Markdown-ish flattening of text blocks for the legacy description field. */
internal fun derivedDescription(blocks: List<ProtoBlock>): String =
    blocks.filterIsInstance<TextBlock>().mapNotNull { block ->
        val md = block.state.toMarkdown().trim()
        if (md.isEmpty()) return@mapNotNull null
        val indent = "  ".repeat(block.indent)
        when (block.kind) {
            TextBlockKind.HEADING1 -> "# $md"
            TextBlockKind.HEADING2 -> "## $md"
            TextBlockKind.QUOTE -> "> $md"
            TextBlockKind.CODE -> "```\n$md\n```"
            TextBlockKind.TODO -> "$indent${if (block.checked) "[x]" else "[ ]"} $md"
            TextBlockKind.BULLET -> "$indent- $md"
            TextBlockKind.NUMBERED -> "${indent}1. $md"
            TextBlockKind.PARAGRAPH -> md
        }
    }.joinToString("\n")

/**
 * Media rows of the note that no block (live or tombstoned) has ever
 * referenced — returned as fresh media blocks ready to append.
 */
internal fun unlinkedMediaBlocks(
    note: NoteWithDoodleAndImage,
    knownMediaIds: Set<String>,
): List<ProtoBlock> {
    val blocks = mutableListOf<ProtoBlock>()
    note.doodleList.filter { it.doodleId !in knownMediaIds }.forEach { doodle ->
        blocks += DoodleBlock().also { it.mediaId = doodle.doodleId }
    }
    note.imageList.filter { it.imageId !in knownMediaIds }.forEach { image ->
        blocks += ImageBlock().also { it.mediaId = image.imageId }
    }
    return blocks
}

/**
 * Ensure every block's orderKey is non-empty and strictly increasing, touching
 * as few blocks as possible: a key is kept when it continues the increasing
 * run; new/invalidated keys are generated between the previous accepted key
 * and the next still-valid one. (A block dragged toward the front keeps its
 * large key and forces regeneration of the keys after it — rare enough that
 * the extra row writes don't warrant a smarter algorithm.)
 */
internal fun normalizeOrderKeys(blocks: List<ProtoBlock>) {
    var prev: String? = null
    blocks.forEachIndexed { index, block ->
        val lower = prev
        // isUsable: keys come back over sync, so they are untrusted input —
        // malformed ones are regenerated rather than crashing between().
        val key = block.orderKey
        if (OrderKeys.isUsable(key) && (lower == null || key > lower)) {
            prev = key
            return@forEachIndexed
        }
        // upper bound: the next key that would itself be accepted
        val next = blocks.subList(index + 1, blocks.size)
            .firstOrNull { OrderKeys.isUsable(it.orderKey) && (lower == null || it.orderKey > lower) }
            ?.orderKey
        block.orderKey = OrderKeys.between(lower, next)
        prev = block.orderKey
    }
}

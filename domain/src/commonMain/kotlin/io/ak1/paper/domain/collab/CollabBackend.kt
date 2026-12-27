package io.ak1.paper.domain.collab

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

/** Someone editing a note live, right now, with a cursor somewhere in it. */
data class Collaborator(
    val accountId: String,
    val name: String,
    /** Stable seed for the avatar/cursor colour so a person keeps one colour. */
    val colorSeed: Int,
    /** Block the collaborator's caret is in, for a presence marker; null if unknown. */
    val cursorBlockId: String? = null,
)

/** Kind of block-level change carried over a live session. */
enum class BlockOpKind { INSERT, UPDATE, REMOVE, MOVE }

/**
 * One block-granular edit, the transport unit of live co-editing. Coarse on
 * purpose: order is a fractional-index key (the same scheme blocks already use,
 * so concurrent inserts don't collide) and [payload] is the opaque serialized
 * block. v1 resolves same-block conflicts last-writer-wins; a text CRDT can be
 * swapped into the backend later without changing this type.
 */
data class BlockOp(
    val kind: BlockOpKind,
    val blockId: String,
    val orderKey: String? = null,
    val payload: String? = null,
)

/** A live editing session on one note: presence in, ops both ways. */
interface CollabSession {
    val collaborators: StateFlow<List<Collaborator>>
    val remoteOps: Flow<BlockOp>
    suspend fun push(op: BlockOp)
    fun close()
}

/**
 * Optional real-time co-editing capability, companion to [ShareBackend]. The
 * open-source app ships [NoOpCollabBackend], whose [session] is always null, so
 * the editor never shows presence or applies remote ops. A local module can
 * contribute a backend (websocket relay + merge) that returns a real session
 * for a shared note.
 */
interface CollabBackend {
    /** A live session for [noteId], or null when co-editing is unavailable. */
    fun session(noteId: String): CollabSession?
}

object NoOpCollabBackend : CollabBackend {
    override fun session(noteId: String): CollabSession? = null
}

/** Convenience no-op session, should a backend want to return an inert one. */
object NoOpCollabSession : CollabSession {
    override val collaborators: StateFlow<List<Collaborator>> =
        kotlinx.coroutines.flow.MutableStateFlow(emptyList<Collaborator>())
    override val remoteOps: Flow<BlockOp> = emptyFlow()
    override suspend fun push(op: BlockOp) {}
    override fun close() {}
}

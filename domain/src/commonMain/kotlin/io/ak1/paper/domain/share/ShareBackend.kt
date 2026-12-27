package io.ak1.paper.domain.share

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Access a share grants to a document. */
enum class ShareRole { VIEWER, EDITOR }

/** A sharable link to a note, with the role it grants. */
data class ShareLink(val shareId: String, val url: String, val role: ShareRole)

/** A document someone else shared with this account. */
data class SharedDoc(val noteId: String, val ownerName: String, val role: ShareRole)

/**
 * Optional "share a note with other people" capability — mirrors [SyncBackend]
 * and [AiService]: the open-source app ships [NoOpShareBackend] (sharing is
 * unavailable and all share UI stays hidden), and a local module can contribute
 * a real backend through DI to add links, roles and "shared with me".
 *
 * Deliberately coarse: it says THAT sharing exists and who may read it, not how
 * any backend stores or transports it. Access control and role enforcement are
 * server-side (the paid boundary), so a client can never grant itself access.
 */
interface ShareBackend {
    /** false in the open-source build → every share affordance hides itself. */
    val available: StateFlow<Boolean>

    /** Notes shared with this account (empty when signed out / no backend). */
    val incomingShares: StateFlow<List<SharedDoc>>

    /** Create (or return) a share link for [noteId] at [role]. */
    suspend fun share(noteId: String, role: ShareRole): ShareLink

    /** Revoke a previously-created share. */
    suspend fun revoke(shareId: String)
}

object NoOpShareBackend : ShareBackend {
    override val available: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
    override val incomingShares: StateFlow<List<SharedDoc>> =
        MutableStateFlow(emptyList<SharedDoc>()).asStateFlow()

    override suspend fun share(noteId: String, role: ShareRole): ShareLink =
        throw IllegalStateException("Sharing is not available in this build")

    override suspend fun revoke(shareId: String) {}
}

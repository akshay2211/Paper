package io.ak1.paper.domain.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The signed-in identity, when a backend provides one. */
data class SyncAccount(
    val id: String,
    val email: String,
    val displayName: String? = null,
)

/**
 * Optional remote-sync capability. The open-source app ships [NoOpSyncBackend]
 * and is fully functional offline; a backend implementation can be contributed
 * through DI (see local-modules support in the build) to add accounts and
 * cross-device sync on top of the local store.
 *
 * Deliberately coarse: this interface describes THAT sync exists, not how any
 * particular backend works.
 */
interface SyncBackend {
    /** null while signed out; sync is inactive without an account. */
    val account: StateFlow<SyncAccount?>

    /** Begin background syncing (no-op when signed out). */
    fun start() {}

    /** Stop background syncing. */
    fun stop() {}

    suspend fun signOut() {}
}

object NoOpSyncBackend : SyncBackend {
    override val account: StateFlow<SyncAccount?> = MutableStateFlow(null).asStateFlow()
}

package io.ak1.paper.domain.model

/**
 * How a version came to exist. MANUAL is a user-initiated "Save version";
 * PRERESTORE is the automatic safety snapshot taken right before a restore so
 * restoring can never lose work. Pruning evicts PRERESTORE rows first.
 */
enum class VersionOrigin(val wire: String) {
    MANUAL("manual"),
    PRERESTORE("prerestore"),
    ;

    companion object {
        fun fromWire(wire: String): VersionOrigin = entries.firstOrNull { it.wire == wire } ?: MANUAL
    }
}

/**
 * One saved state of a note: metadata only — the frozen blocks are loaded
 * separately via VersionsRepository.getBlocks. [sizeBytes] is the serialized
 * snapshot size, the unit the storage-accounting work will sum per user.
 */
data class NoteVersion(
    val versionId: String,
    val noteId: String,
    /** User-given label; null renders as a plain "Saved state". */
    val name: String?,
    val origin: VersionOrigin,
    val createdOn: Long,
    val sizeBytes: Long,
)

/**
 * Retention knobs, injected so a later Citadel `versions` entitlement can
 * raise the cap per-user without touching call sites. One source of truth —
 * the server enforces the same number on insert.
 */
data class VersionPolicy(
    val maxVersionsPerNote: Int = 10,
)

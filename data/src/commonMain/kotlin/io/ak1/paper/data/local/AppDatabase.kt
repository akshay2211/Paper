package io.ak1.paper.data.local

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.RenameColumn
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.migration.AutoMigrationSpec
import io.ak1.paper.data.entity.BlockEntity
import io.ak1.paper.data.entity.DoodleEntity
import io.ak1.paper.data.entity.FolderEntity
import io.ak1.paper.data.entity.ImageEntity
import io.ak1.paper.data.entity.NoteEntity
import io.ak1.paper.data.entity.NoteVersionEntity

internal const val DATABASE_NAME = "database-paper"

@Database(
    version = 12,
    entities = [NoteEntity::class, DoodleEntity::class, ImageEntity::class, FolderEntity::class, BlockEntity::class, NoteVersionEntity::class],
    autoMigrations = [
        AutoMigration(from = 3, to = 4, spec = AppDatabase.MIGRATION_3_4::class),
        AutoMigration(from = 4, to = 5, spec = AppDatabase.MIGRATION_4_5::class),
        AutoMigration(from = 5, to = 6, spec = AppDatabase.MIGRATION_5_6::class),
        // v7: sync metadata columns (deleted/pendingSync/syncedRevision) —
        // pure additions with defaults, no spec needed.
        AutoMigration(from = 6, to = 7),
        // v8: block_table (block-based editor) — new table only. Existing note
        // bodies are NOT backfilled here: blocks are derived lazily on first
        // read of each note, which also covers notes that arrive over sync
        // from devices still writing only `description`.
        AutoMigration(from = 7, to = 8),
        // v9: image blob-transfer flag — pure addition with default.
        AutoMigration(from = 8, to = 9),
        // v10: notes.parentNoteId (nested pages) — nullable addition, no spec.
        AutoMigration(from = 9, to = 10),
        // v11: folder_table gains sync metadata + orderKey (folders become the
        // fifth synced collection) — pure additions with defaults, no spec.
        AutoMigration(from = 10, to = 11),
        // v12: note_version_table (version history snapshots) — new table only.
        AutoMigration(from = 11, to = 12),
    ],
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun folderDao(): FolderDao
    abstract fun doodleDao(): DoodleDao
    abstract fun imageDao(): ImageDao
    abstract fun blockDao(): BlockDao
    abstract fun versionDao(): VersionDao
    abstract fun syncDao(): SyncDao

    // Repeated @DeleteColumn, not @DeleteColumn.Entries: the explicit container
    // annotation fails KSP type resolution on native targets ([MissingType]).
    @RenameColumn(tableName = "notes_table", fromColumnName = "id", toColumnName = "noteId")
    @DeleteColumn(tableName = "notes_table", columnName = "imageText")
    @DeleteColumn(tableName = "notes_table", columnName = "doodle")
    class MIGRATION_3_4 : AutoMigrationSpec

    class MIGRATION_4_5 : AutoMigrationSpec

    // Media blobs moved to files referenced by uri; the inline base64 copies
    // were written but never read.
    @DeleteColumn(tableName = "doodle_table", columnName = "base64Text")
    @DeleteColumn(tableName = "image_table", columnName = "imageText")
    class MIGRATION_5_6 : AutoMigrationSpec
}

// The Room compiler generates the `actual` implementations per target.
@Suppress("KotlinNoActualForExpect", "EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** Platform builders funnel through here so every target gets the same migration policy. */
fun RoomDatabase.Builder<AppDatabase>.buildConfigured(): AppDatabase = this
    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
    .fallbackToDestructiveMigration(dropAllTables = true)
    .build()

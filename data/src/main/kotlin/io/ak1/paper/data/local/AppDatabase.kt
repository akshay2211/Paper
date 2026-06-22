package io.ak1.paper.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.RenameColumn
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import io.ak1.paper.data.entity.DoodleEntity
import io.ak1.paper.data.entity.FolderEntity
import io.ak1.paper.data.entity.ImageEntity
import io.ak1.paper.data.entity.NoteEntity

@Database(
    version = 5,
    entities = [NoteEntity::class, DoodleEntity::class, ImageEntity::class, FolderEntity::class],
    autoMigrations = [
        AutoMigration(from = 3, to = 4, spec = AppDatabase.MIGRATION_3_4::class),
        AutoMigration(from = 4, to = 5, spec = AppDatabase.MIGRATION_4_5::class),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun folderDao(): FolderDao
    abstract fun doodleDao(): DoodleDao
    abstract fun imageDao(): ImageDao

    @RenameColumn(tableName = "notes_table", fromColumnName = "id", toColumnName = "noteId")
    @DeleteColumn.Entries(
        DeleteColumn(tableName = "notes_table", columnName = "imageText"),
        DeleteColumn(tableName = "notes_table", columnName = "doodle"),
    )
    class MIGRATION_3_4 : AutoMigrationSpec

    class MIGRATION_4_5 : AutoMigrationSpec
}

package io.ak1.paper.data.local

import android.content.Context
import androidx.room.Room

/**
 * Keeps the framework SQLite driver and the pre-KMP database name so existing
 * installs keep their data.
 */
fun buildAppDatabase(context: Context): AppDatabase =
    Room.databaseBuilder<AppDatabase>(context, DATABASE_NAME)
        .buildConfigured()

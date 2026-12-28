@file:OptIn(ExperimentalUuidApi::class)

package io.ak1.paper

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.android.inject
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

const val ACTION_NEW_NOTE = "io.ak1.paper.action.NEW_NOTE"

class MainActivity : ComponentActivity() {

    private val notesRepository: NotesRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val startNoteId = startNoteIdFromIntent()
        setContent { RootComponent(startNoteId = startNoteId) }
    }

    /**
     * Shared text (ACTION_SEND) becomes a persisted note opened in the editor;
     * the launcher shortcut opens a fresh editor (the note is only created once
     * something is typed).
     */
    private fun startNoteIdFromIntent(): String? = when {
        intent?.action == Intent.ACTION_SEND && intent.type == "text/plain" -> {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            if (text.isEmpty()) {
                null
            } else {
                val note = Note(folderId = DEFAULT_FOLDER_ID, description = text)
                runBlocking { notesRepository.create(note) }
                note.noteId
            }
        }
        intent?.action == ACTION_NEW_NOTE -> Uuid.random().toString()
        else -> null
    }
}

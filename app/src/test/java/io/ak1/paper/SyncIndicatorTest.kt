package io.ak1.paper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import io.ak1.paper.domain.sync.SyncAccount
import io.ak1.paper.domain.sync.SyncBackend
import io.ak1.paper.domain.sync.SyncLocalStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.koin.core.context.GlobalContext
import org.koin.core.module.Module
import org.koin.dsl.module

private object SignedInBackend : SyncBackend {
    override val account: StateFlow<SyncAccount?> =
        MutableStateFlow<SyncAccount?>(SyncAccount(id = "test-user", email = "test@example.com"))
            .asStateFlow()
}

/**
 * Renders the per-note sync indicator with a signed-in backend — the rest of
 * the suite runs signed-out (NoOp backend) and must never show sync chrome,
 * which the unchanged goldens already pin.
 */
class SyncIndicatorTest : PaperUiTest() {

    override fun extraKoinModules(): List<Module> =
        listOf(module { single<SyncBackend> { SignedInBackend } })

    @Test
    fun pendingNoteShowsWaitingMarkThatFlipsToSyncedOnAck() {
        val id = seedNote("indicator note") // repository writes are born dirty
        waitForText("indicator note")

        composeRule.onNodeWithContentDescription("Waiting to sync").assertIsDisplayed()

        // simulate the engine ack'ing the pushed row, through the same domain
        // port a real backend uses — no Room types on the app test classpath
        val store = GlobalContext.get().get<SyncLocalStore>()
        runBlocking {
            val pushed = store.dirtyNotes().single { it.noteId == id }
            store.applyNoteAck(id, pushed.updatedOn, revision = 1)
        }

        waitForContentDescription("Synced")
        composeRule.onNodeWithContentDescription("Synced").assertIsDisplayed()
    }
}

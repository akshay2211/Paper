package io.ak1.paper

import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.os.Looper
import java.time.Duration

/**
 * Base for Robolectric-hosted compose tests driving the real [MainActivity]
 * with the real Koin graph (Room + DataStore live on the per-test sandbox
 * filesystem, so tests are isolated without fakes).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
abstract class PaperUiTest {

    protected val composeRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity> =
        createAndroidComposeRule()

    /** Extra Koin overrides a test class needs (e.g. a signed-in SyncBackend). */
    protected open fun extraKoinModules(): List<org.koin.core.module.Module> = emptyList()

    // Koin is started by App.onCreate during Robolectric environment setup — before
    // rules run. Pin the injected random palette index so rendering is deterministic,
    // and stop Koin afterwards so the next test's App.onCreate can start it again.
    private val koinLifecycle = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                loadKoinModules(module { factory { 5 } })
                loadKoinModules(extraKoinModules())
                try {
                    base.evaluate()
                } finally {
                    stopKoin()
                }
            }
        }
    }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(koinLifecycle).around(composeRule)

    /**
     * Inserts a note through the real repository and returns its id. Pass distinct
     * [updatedOn] values when seeding several notes — same-millisecond timestamps
     * make the list order (ORDER BY updatedOn DESC) nondeterministic.
     */
    protected fun seedNote(text: String, updatedOn: Long = System.currentTimeMillis()): String {
        val repository = GlobalContext.get().get<NotesRepository>()
        val note = Note(
            folderId = DEFAULT_FOLDER_ID,
            description = text,
            createdOn = updatedOn,
            updatedOn = updatedOn,
        )
        runBlocking { repository.create(note) }
        return note.noteId
    }

    /** Advances the Robolectric main-looper clock so debounces/delays fire. */
    protected fun advanceClock(millis: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
        composeRule.waitForIdle()
    }

    protected fun waitForText(text: String, timeoutMillis: Long = 5_000) {
        composeRule.waitUntil(timeoutMillis) {
            composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    protected fun waitForTextGone(text: String, timeoutMillis: Long = 5_000) {
        composeRule.waitUntil(timeoutMillis) {
            composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isEmpty()
        }
    }

    /** The block editor's body loads asynchronously; wait for the text field. */
    protected fun waitForEditorField(timeoutMillis: Long = 5_000) {
        composeRule.waitUntil(timeoutMillis) {
            composeRule.onAllNodes(hasSetTextAction(), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    protected fun waitForContentDescription(description: String, timeoutMillis: Long = 5_000) {
        composeRule.waitUntil(timeoutMillis) {
            composeRule.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
        }
    }
}

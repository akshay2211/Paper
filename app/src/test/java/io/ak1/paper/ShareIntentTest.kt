package io.ak1.paper

import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.loadKoinModules
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ShareIntentTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @After
    fun tearDown() {
        stopKoin()
    }

    private fun launch(intent: Intent.() -> Unit): ActivityScenario<MainActivity> {
        loadKoinModules(module { factory { 5 } })
        val launchIntent = Intent(
            ApplicationProvider.getApplicationContext(),
            MainActivity::class.java,
        ).apply(intent)
        return ActivityScenario.launch(launchIntent)
    }

    @Test
    fun sharedTextOpensPrefilledEditor() {
        launch {
            action = Intent.ACTION_SEND
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "shared from the browser")
        }.use {
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("shared from the browser", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithContentDescription("Save note")
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    @Test
    fun newNoteShortcutOpensEmptyEditor() {
        launch { action = ACTION_NEW_NOTE }.use {
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithContentDescription("Save note")
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
}

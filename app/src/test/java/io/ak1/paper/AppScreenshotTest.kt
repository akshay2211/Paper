package io.ak1.paper

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test

/**
 * Golden screenshots per stable screen state. Captures are no-ops during plain
 * test runs; use the Roborazzi tasks:
 *
 *   ./gradlew :app:recordRoborazziDebug   # (re)record goldens into src/test/screenshots
 *   ./gradlew :app:verifyRoborazziDebug   # fail on visual regressions
 *
 * Record and verify with -Ppaper.localModules=false when a local-modules/
 * checkout exists: goldens must capture the open configuration CI builds —
 * local modules add rows (e.g. Account/AI in settings) that CI never renders.
 */
class AppScreenshotTest : PaperUiTest() {

    private fun capture(name: String) {
        // onFirst: screens reached through the bottom sheet contribute a second root
        composeRule.onAllNodes(isRoot()).onFirst()
            .captureRoboImage(
                "src/test/screenshots/$name.png",
                // Goldens are recorded on macOS but verified on Linux CI; Skia
                // anti-aliases curves slightly differently per OS, so allow 1%
                // changed pixels before failing. Real regressions blow past this.
                roborazziOptions = RoborazziOptions(
                    compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
                ),
            )
    }

    @Test
    fun homeEmpty() {
        waitForText("Paper")
        capture("home_empty")
    }

    @Test
    fun homeWithNotes() {
        val now = System.currentTimeMillis()
        seedNote("Groceries: oat milk, rye bread, eggs", updatedOn = now - 150_000)
        seedNote("Ideas for the weekend trip", updatedOn = now - 90_000)
        waitForText("Groceries")
        capture("home_with_notes")
    }

    @Test
    fun noteEditor() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")
        waitForEditorField()
        composeRule.onNode(hasSetTextAction(), useUnmergedTree = true).performTextInput("A note being written")
        waitForText("A note being written")
        capture("note_editor")
    }

    @Test
    fun homeChecklistCard() {
        val now = System.currentTimeMillis()
        seedNote("Plan for the day\n[x] Buy food\n[ ] Gym\n[ ] Invest", updatedOn = now - 90_000)
        seedNote("Weekend trip ideas\nGokarna beaches and a scooter rental", updatedOn = now - 150_000)
        waitForText("Plan for the day")
        capture("home_checklist_card")
    }

    @Test
    fun homeImageCard() {
        // Deterministic image loads: every request resolves to a flat sky fill,
        // so the golden never depends on disk or network.
        val engine = coil3.test.FakeImageLoaderEngine.Builder()
            .default(coil3.ColorImage(0xFF57C4E5.toInt()))
            .build()
        @OptIn(coil3.annotation.DelicateCoilApi::class)
        coil3.SingletonImageLoader.setUnsafe { context ->
            coil3.ImageLoader.Builder(context).components { add(engine) }.build()
        }
        val now = System.currentTimeMillis()
        val noteId = seedNote("Trip moodboard\nShots from the coast", updatedOn = now - 90_000)
        val images = org.koin.core.context.GlobalContext.get()
            .get<io.ak1.paper.domain.repository.ImageRepository>()
        kotlinx.coroutines.runBlocking {
            images.create(io.ak1.paper.domain.model.Image(attachedNoteId = noteId, uri = "fake://cover"))
        }
        waitForText("Trip moodboard")
        advanceClock(500)
        capture("home_image_card")
    }

    @Test
    fun noteEditorToolbarExpanded() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Save note")
        waitForEditorField()
        composeRule.onNode(hasSetTextAction(), useUnmergedTree = true).performTextInput("Formatting demo")
        waitForText("Formatting demo")
        composeRule.onNodeWithContentDescription("Formatting").performClick()
        waitForContentDescription("Hide formatting")
        capture("note_editor_toolbar_expanded")
    }

    @Test
    fun searchResults() {
        seedNote("apple pie recipe")
        waitForText("apple pie recipe")
        composeRule.onNodeWithContentDescription("Search").performClick()
        waitForContentDescription("Back")
        composeRule.onNode(hasSetTextAction(), useUnmergedTree = true).performTextInput("apple")
        advanceClock(400)
        waitForText("apple pie recipe")
        capture("search_results")
    }

    @Test
    fun settingsDefault() {
        composeRule.onNodeWithContentDescription("Settings").performClick()
        waitForText("Theme")
        capture("settings_default")
    }

    @Test
    fun settingsDarkMode() {
        composeRule.onNodeWithContentDescription("Settings").performClick()
        waitForText("Theme")
        composeRule.onNodeWithTag("switch_theme").performClick()
        waitForText("Light mode is Selected")
        composeRule.onNodeWithTag("switch_dark_mode").performClick()
        waitForText("Dark mode is Selected")
        capture("settings_dark_mode")
    }

    @Test
    fun optionsSheet() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Note options")
        composeRule.onNodeWithContentDescription("Note options").performClick()
        waitForText("Add Doodle")
        capture("note_options_sheet")
    }

    @Test
    fun doodleCanvas() {
        composeRule.onNodeWithContentDescription("New note").performClick()
        waitForContentDescription("Note options")
        composeRule.onNodeWithContentDescription("Note options").performClick()
        waitForText("Add Doodle")
        composeRule.onNodeWithText("Add Doodle").performClick()
        waitForText("Doodle")
        capture("doodle_canvas")
    }
}

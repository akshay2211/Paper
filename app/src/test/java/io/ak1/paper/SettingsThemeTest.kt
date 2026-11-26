package io.ak1.paper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Test

class SettingsThemeTest : PaperUiTest() {

    private fun openSettings() {
        composeRule.onNodeWithContentDescription("Settings").performClick()
        waitForText("Theme")
    }

    @Test
    fun defaultsToSystemTheme() {
        openSettings()
        composeRule.onNodeWithText("Default theme is Selected").assertIsDisplayed()
        composeRule.onNodeWithTag("switch_theme").assertIsOff()
    }

    @Test
    fun enablingCustomThemeRevealsDarkModeRow() {
        openSettings()
        composeRule.onNodeWithTag("switch_theme").performClick()

        waitForText("Light mode is Selected")
        composeRule.onNodeWithText("Dark Mode").assertIsDisplayed()
        composeRule.onNodeWithTag("switch_theme").assertIsOn()
        composeRule.onNodeWithTag("switch_dark_mode").assertIsOff()
    }

    @Test
    fun enablingDarkModeUpdatesLabel() {
        openSettings()
        composeRule.onNodeWithTag("switch_theme").performClick()
        waitForText("Light mode is Selected")

        composeRule.onNodeWithTag("switch_dark_mode").performClick()
        waitForText("Dark mode is Selected")
        composeRule.onNodeWithTag("switch_dark_mode").assertIsOn()
    }

    @Test
    fun disablingCustomThemeFallsBackToSystem() {
        openSettings()
        composeRule.onNodeWithTag("switch_theme").performClick()
        waitForText("Light mode is Selected")

        composeRule.onNodeWithTag("switch_theme").performClick()
        waitForText("Default theme is Selected")
    }

    @Test
    fun externalLinkButtonsAreShown() {
        openSettings()
        composeRule.onNodeWithText("Get Source").assertIsDisplayed()
        composeRule.onNodeWithText("Spare a Star").assertIsDisplayed()
        composeRule.onNodeWithText("File a Bug").assertIsDisplayed()
    }
}

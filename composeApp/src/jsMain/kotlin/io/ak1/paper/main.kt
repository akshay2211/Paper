package io.ak1.paper

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import io.ak1.paper.di.initPaperKoin

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    initPaperKoin()
    ComposeViewport(viewportContainerId = "composeApp") {
        PaperApp()
    }
}

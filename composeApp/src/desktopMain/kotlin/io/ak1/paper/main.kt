package io.ak1.paper

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.ak1.paper.di.initPaperKoin

fun main() {
    initPaperKoin()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Paper",
            state = rememberWindowState(size = DpSize(1000.dp, 720.dp)),
        ) {
            PaperApp()
        }
    }
}

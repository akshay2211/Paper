package io.ak1.paper

import androidx.compose.ui.window.ComposeUIViewController
import io.ak1.paper.di.initPaperKoin
import platform.UIKit.UIViewController

private var koinStarted = false

/** Entry point called from Swift (iosApp/ContentView.swift). */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController {
    if (!koinStarted) {
        initPaperKoin()
        koinStarted = true
    }
    return ComposeUIViewController { PaperApp() }
}

package io.ak1.paper

// Web uses the legacy single-body editor; the block editor freezes on
// single-threaded JS. See EditorConfig.kt.
actual val usesBlockEditor: Boolean = false

package io.ak1.paper.data

/**
 * Minimal `window.localStorage` access shared by js and wasmJs. Callers handle
 * failures (privacy mode, quota) — the actuals just bridge to the browser API.
 */
internal expect fun localStorageGetItem(key: String): String?

internal expect fun localStorageSetItem(key: String, value: String)
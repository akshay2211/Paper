package io.ak1.paper.data

import kotlinx.browser.localStorage

internal actual fun localStorageGetItem(key: String): String? = localStorage.getItem(key)

internal actual fun localStorageSetItem(key: String, value: String) {
    localStorage.setItem(key, value)
}
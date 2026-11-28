package io.ak1.paper.data

internal actual fun localStorageGetItem(key: String): String? =
    js("localStorage.getItem(key)")

internal actual fun localStorageSetItem(key: String, value: String) {
    setItem(key, value)
}

private fun setItem(key: String, value: String) {
    js("localStorage.setItem(key, value)")
}
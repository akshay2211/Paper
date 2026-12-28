@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

class ExtensionsTest {

    private fun now() = Clock.System.now().toEpochMilliseconds()

    @Test
    fun timeAgoBuckets() {
        assertEquals("just now", (now() - 30_000).timeAgo())
        assertEquals("5 min ago", (now() - 5 * 60_000).timeAgo())
        assertEquals("3 hr ago", (now() - 3 * 3_600_000).timeAgo())
        assertEquals("1 day ago", (now() - 25 * 3_600_000).timeAgo())
        assertEquals("2 days ago", (now() - 49 * 3_600_000).timeAgo())
        assertEquals("2 weeks ago", (now() - 15L * 86_400_000).timeAgo())
    }

    @Test
    fun gridTrimKeepsShortTextUntouched() {
        assertEquals("short note", "short note".gridTrim())
    }

    @Test
    fun gridTrimEllipsizesLongText() {
        val long = "x".repeat(150)
        val trimmed = long.gridTrim()
        assertEquals(103, trimmed.length)
        assertEquals("x".repeat(100) + "...", trimmed)
    }
}

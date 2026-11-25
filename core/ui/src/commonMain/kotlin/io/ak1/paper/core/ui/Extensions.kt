@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.core.ui

import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Multiplatform replacement for android.text.format.DateUtils.getRelativeTimeSpanString.
 * Not localized — the previous Android impl gave us "5 minutes ago" in the device locale;
 * cross-platform we get the English buckets below. Worth refining per-target with proper
 * ICU on iOS/Desktop if localisation matters.
 */
fun Long.timeAgo(): String {
    val diffSec = (Clock.System.now().toEpochMilliseconds() - this) / 1000
    return when {
        diffSec < 60 -> "just now"
        diffSec < 3600 -> "${diffSec / 60} min ago"
        diffSec < 86_400 -> "${diffSec / 3600} hr ago"
        diffSec < 604_800 -> "${diffSec / 86_400} day${if (diffSec / 86_400 == 1L) "" else "s"} ago"
        else -> "${diffSec / 604_800} week${if (diffSec / 604_800 == 1L) "" else "s"} ago"
    }
}

fun Long.timeAgoInSeconds(): String = timeAgo()

fun String.gridTrim(maxDigits: Int = 100): String =
    if (length > maxDigits) "${substring(0, maxDigits)}..." else this

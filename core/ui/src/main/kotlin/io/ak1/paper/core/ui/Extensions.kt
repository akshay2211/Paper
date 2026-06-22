package io.ak1.paper.core.ui

import android.text.format.DateUtils
import java.util.Calendar

fun Long.timeAgo(): String = DateUtils.getRelativeTimeSpanString(
    this,
    Calendar.getInstance().timeInMillis,
    DateUtils.DAY_IN_MILLIS,
).toString()

fun Long.timeAgoInSeconds(): String = DateUtils.getRelativeTimeSpanString(
    this,
    Calendar.getInstance().timeInMillis,
    DateUtils.SECOND_IN_MILLIS,
).toString()

fun String.gridTrim(maxDigits: Int = 100): String =
    if (length > maxDigits) "${substring(0, maxDigits)}..." else this

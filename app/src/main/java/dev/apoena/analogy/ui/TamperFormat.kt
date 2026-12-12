package dev.apoena.analogy.ui

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val DAY_PATTERN = "d MMM"
private const val TIME_PATTERN = "HH:mm"

/** "12 Dec, 21:04 – 21:40", naming the second date only when the interval crosses midnight. */
fun tamperSpan(
    from: ZonedDateTime,
    to: ZonedDateTime,
    locale: Locale = Locale.getDefault(),
): String {
    val day = DateTimeFormatter.ofPattern(DAY_PATTERN, locale)
    val time = DateTimeFormatter.ofPattern(TIME_PATTERN, locale)
    val end = if (from.toLocalDate() == to.toLocalDate()) time.format(to)
    else "${day.format(to)}, ${time.format(to)}"
    return "${day.format(from)}, ${time.format(from)} – $end"
}

/** "12 Dec, 21:04", for an interval that has not ended yet. */
fun tamperStart(from: ZonedDateTime, locale: Locale = Locale.getDefault()): String =
    DateTimeFormatter.ofPattern("$DAY_PATTERN, $TIME_PATTERN", locale).format(from)

/** "36 min", "2 h", "2 h 5 min". Whole minutes, because that is what the Balance is counted in. */
fun durationLabel(millis: Long): String {
    val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(millis)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        totalMinutes < 1 -> "under a minute"
        hours == 0L -> "$minutes min"
        minutes == 0L -> "$hours h"
        else -> "$hours h $minutes min"
    }
}

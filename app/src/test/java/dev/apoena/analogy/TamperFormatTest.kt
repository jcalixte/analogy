package dev.apoena.analogy

import dev.apoena.analogy.ui.durationLabel
import dev.apoena.analogy.ui.tamperSpan
import dev.apoena.analogy.ui.tamperStart
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.concurrent.TimeUnit

class TamperFormatTest {

    private fun at(day: Int, hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, ZoneId.of("Europe/Paris"))

    @Test
    fun `an interval inside one day names the date once`() {
        assertEquals(
            "12 Dec, 21:04 – 21:40",
            tamperSpan(at(12, 21, 4), at(12, 21, 40), Locale.ENGLISH),
        )
    }

    @Test
    fun `an interval across midnight names both dates`() {
        assertEquals(
            "12 Dec, 23:50 – 13 Dec, 00:20",
            tamperSpan(at(12, 23, 50), at(13, 0, 20), Locale.ENGLISH),
        )
    }

    @Test
    fun `an open interval is only its start`() {
        assertEquals("12 Dec, 21:04", tamperStart(at(12, 21, 4), Locale.ENGLISH))
    }

    @Test
    fun `durations read in whole minutes, then hours`() {
        assertEquals("under a minute", durationLabel(TimeUnit.SECONDS.toMillis(59)))
        assertEquals("36 min", durationLabel(TimeUnit.MINUTES.toMillis(36)))
        assertEquals("2 h", durationLabel(TimeUnit.HOURS.toMillis(2)))
        assertEquals("2 h 5 min", durationLabel(TimeUnit.MINUTES.toMillis(125)))
    }
}

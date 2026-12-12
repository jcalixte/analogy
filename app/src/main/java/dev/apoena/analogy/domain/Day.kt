package dev.apoena.analogy.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * A Day runs 04:00 to 04:00 rather than midnight to midnight: a midnight boundary would
 * make 23:58 the worst moment to want time and 00:01 the best, which is the wrong
 * incentive at bedtime.
 */
val DAY_BOUNDARY: Duration = Duration.ofHours(4)

fun dayOf(instant: Instant, zone: ZoneId): LocalDate =
    instant.minus(DAY_BOUNDARY).atZone(zone).toLocalDate()

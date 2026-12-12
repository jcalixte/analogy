package dev.apoena.analogy.domain

import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * The Balance and the Day it belongs to. Held as one value so that rolling the Day and
 * clearing the Balance can never happen separately.
 */
data class Ledger(
    val balanceMillis: Long = 0L,
    val day: LocalDate? = null,
    val dayGrantIssued: Boolean = false,
) {
    val balanceMinutesCeil: Int
        get() = Math.ceil(balanceMillis / 60_000.0).toInt()

    val isSpent: Boolean get() = balanceMillis <= 0L

    /** At the Day boundary the Balance is wiped and a new Day Grant becomes available. */
    fun rolledTo(today: LocalDate): Ledger =
        if (day == today) this else Ledger(balanceMillis = 0L, day = today, dayGrantIssued = false)

    /** A Grant *sets* the Balance; it never adds. Applying one twice is therefore harmless. */
    fun granted(grantSizeMinutes: Int): Ledger =
        copy(balanceMillis = TimeUnit.MINUTES.toMillis(clampGrantSize(grantSizeMinutes).toLong()))

    fun dayGranted(grantSizeMinutes: Int): Ledger =
        granted(grantSizeMinutes).copy(dayGrantIssued = true)

    fun consumed(millis: Long): Ledger =
        copy(balanceMillis = (balanceMillis - millis).coerceAtLeast(0L))
}

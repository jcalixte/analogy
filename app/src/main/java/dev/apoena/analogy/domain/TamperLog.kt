package dev.apoena.analogy.domain

/**
 * An interval during which the app could not enforce Restriction. Deliberately not phrased as
 * cheating: a battery manager killing the service and a deliberate disable are indistinguishable
 * from inside the app.
 */
data class TamperEntry(val fromEpochMillis: Long, val toEpochMillis: Long) {
    val durationMillis: Long get() = (toEpochMillis - fromEpochMillis).coerceAtLeast(0L)
}

/** Below this, a gap is a reboot or a service restart rather than something worth recording. */
const val TAMPER_GAP_THRESHOLD_MILLIS = 5 * 60 * 1000L

fun encodeTamperLog(entries: List<TamperEntry>): String =
    entries.joinToString("\n") { "${it.fromEpochMillis}|${it.toEpochMillis}" }

fun decodeTamperLog(raw: String): List<TamperEntry> =
    raw.lineSequence()
        .mapNotNull { line ->
            val parts = line.split('|')
            if (parts.size != 2) return@mapNotNull null
            val from = parts[0].toLongOrNull() ?: return@mapNotNull null
            val to = parts[1].toLongOrNull() ?: return@mapNotNull null
            TamperEntry(from, to)
        }
        .toList()

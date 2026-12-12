package dev.apoena.analogy.domain

/**
 * The Grant Size is editable from the app; the ceiling is not. Keeping the cap in code means
 * the worst an 11pm impulse can do is double the allowance, not remove it.
 */
const val GRANT_SIZE_DEFAULT_MINUTES = 30
const val GRANT_SIZE_CEILING_MINUTES = 60
const val GRANT_SIZE_FLOOR_MINUTES = 5

fun clampGrantSize(minutes: Int): Int =
    minutes.coerceIn(GRANT_SIZE_FLOOR_MINUTES, GRANT_SIZE_CEILING_MINUTES)

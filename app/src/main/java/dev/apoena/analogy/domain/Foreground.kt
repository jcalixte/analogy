package dev.apoena.analogy.domain

/**
 * How long after going Home an event from the app just left is treated as its dying echo
 * rather than as a return to it.
 */
const val HOME_ECHO_MILLIS = 1_000L

/**
 * An app fires a window event as it is backgrounded, and that event arrives after the decision
 * to leave it. Adopting it as the foreground app puts the Block Screen back up over the home
 * screen, which reads as a Go home button that half worked.
 */
fun isHomeEcho(eventPackage: String, leftPackage: String?, millisSinceHome: Long): Boolean =
    eventPackage == leftPackage && millisSinceHome < HOME_ECHO_MILLIS

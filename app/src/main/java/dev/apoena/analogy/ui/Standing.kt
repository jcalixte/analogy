package dev.apoena.analogy.ui

/** What Analogy is doing right now, for the line under the dial. */
enum class Standing {
    /** The accessibility service is not running, so nothing can be enforced. */
    SERVICE_OFF,

    /** The Enforcement Switch is off. */
    SWITCHED_OFF,

    /** No Home Network is chosen, so Restriction can never become active. */
    NO_HOME_NETWORK,

    /** Not joined to the Home Network: Restriction is dormant and the Balance keeps. */
    DORMANT,

    /** Restriction is active and there is Balance left. */
    ACTIVE,

    /** Restriction is active and the Balance is spent. */
    SPENT,
}

/**
 * Rules things out in the order that explains the most: a phone with the service off is not
 * "dormant", it is not enforcing, wherever it happens to be.
 *
 * An unreadable SSID arrives as null and counts as not joined, which is also how the
 * enforcement service treats it, so the screen never claims a Restriction that is not there.
 */
fun standingOf(
    serviceEnabled: Boolean,
    enforcementEnabled: Boolean,
    homeSsid: String?,
    joinedSsid: String?,
    balanceSpent: Boolean,
): Standing = when {
    !serviceEnabled -> Standing.SERVICE_OFF
    !enforcementEnabled -> Standing.SWITCHED_OFF
    homeSsid.isNullOrBlank() -> Standing.NO_HOME_NETWORK
    joinedSsid != homeSsid -> Standing.DORMANT
    balanceSpent -> Standing.SPENT
    else -> Standing.ACTIVE
}

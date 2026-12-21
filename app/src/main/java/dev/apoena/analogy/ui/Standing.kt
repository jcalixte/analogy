package dev.apoena.analogy.ui

/** What Analogy is doing right now, for the line under the dial. */
enum class Standing {
    /** The accessibility service is not running, so nothing can be enforced. */
    SERVICE_OFF,

    /** The Enforcement Switch is off. */
    SWITCHED_OFF,

    /** No Home Network is chosen, so Restriction can never become active. */
    NO_HOME_NETWORK,

    /** Android hides the SSID from Analogy, so it cannot tell whether it is home. */
    NETWORK_UNREADABLE,

    /** Not joined to any Home Network: Restriction is dormant and the Balance keeps. */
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
 * An unreadable SSID arrives as null, exactly like being off wifi, so readability is asked
 * separately: otherwise the screen says "not joined" to someone standing in their kitchen.
 */
fun standingOf(
    serviceEnabled: Boolean,
    enforcementEnabled: Boolean,
    homeSsids: Set<String>,
    networkReadable: Boolean,
    joinedSsid: String?,
    balanceSpent: Boolean,
): Standing = when {
    !serviceEnabled -> Standing.SERVICE_OFF
    !enforcementEnabled -> Standing.SWITCHED_OFF
    homeSsids.none(String::isNotBlank) -> Standing.NO_HOME_NETWORK
    !networkReadable -> Standing.NETWORK_UNREADABLE
    joinedSsid !in homeSsids -> Standing.DORMANT
    balanceSpent -> Standing.SPENT
    else -> Standing.ACTIVE
}

package dev.apoena.analogy.domain

/** Everything the enforcement decision depends on, gathered in one place. */
data class Conditions(
    val onHomeNetwork: Boolean,
    val screenOn: Boolean,
    val foregroundIsBlockedApp: Boolean,
    val enforcementEnabled: Boolean = true,
    val deviceUnlocked: Boolean = true,
)

data class Enforcement(
    val restrictionActive: Boolean,
    val consuming: Boolean,
    val showBlockScreen: Boolean,
)

fun enforce(conditions: Conditions, ledger: Ledger): Enforcement {
    val restrictionActive = conditions.onHomeNetwork && conditions.enforcementEnabled
    val spending = restrictionActive && conditions.foregroundIsBlockedApp
    return Enforcement(
        restrictionActive = restrictionActive,
        consuming = spending && conditions.screenOn && conditions.deviceUnlocked &&
            !ledger.isSpent,
        showBlockScreen = spending && ledger.isSpent,
    )
}

/**
 * The Day Grant fires on the first moment Restriction is *active* in a Day, not on a join
 * event: a phone that stays on the Home Network overnight never joins anything.
 */
fun needsDayGrant(enforcement: Enforcement, ledger: Ledger): Boolean =
    enforcement.restrictionActive && !ledger.dayGrantIssued

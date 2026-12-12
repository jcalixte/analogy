package dev.apoena.analogy.domain

/** The user's own Store apps: tools built on purpose, so Allowed Apps until unticked. */
const val DEFAULT_ALLOWED_PREFIX = "dev.apoena."

fun isAllowedByDefault(packageName: String): Boolean =
    packageName.startsWith(DEFAULT_ALLOWED_PREFIX)

/**
 * Which apps the user has made Allowed Apps.
 *
 * A default is a rule, not a seeded list, so it also covers an app installed tomorrow. That is
 * why unticking one has to be remembered separately: there is no entry to remove.
 */
data class AllowedApps(
    val ticked: Set<String> = emptySet(),
    val unticked: Set<String> = emptySet(),
) {
    operator fun contains(packageName: String): Boolean =
        packageName in ticked || (isAllowedByDefault(packageName) && packageName !in unticked)

    fun with(packageName: String, allowed: Boolean): AllowedApps {
        val byDefault = isAllowedByDefault(packageName)
        return if (allowed) {
            AllowedApps(
                ticked = if (byDefault) ticked else ticked + packageName,
                unticked = unticked - packageName,
            )
        } else {
            AllowedApps(
                ticked = ticked - packageName,
                unticked = if (byDefault) unticked + packageName else unticked,
            )
        }
    }
}

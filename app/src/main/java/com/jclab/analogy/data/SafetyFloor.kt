package com.jclab.analogy.data

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.telecom.TelecomManager

/**
 * Packages that are Allowed Apps no matter what the user picks. Without this, a bug at zero
 * Balance could leave the phone unable to place a call or reach Settings — and Settings is the
 * only way to switch the enforcement off.
 */
class SafetyFloor(private val context: Context) {

    val packages: Set<String> by lazy {
        buildSet {
            add(context.packageName)
            add("com.android.systemui")
            addNotNull(launcherPackage())
            addNotNull(dialerPackage())
            addNotNull(settingsPackage())
            addNotNull(inputMethodPackage())
            addAll(PERMISSION_CONTROLLERS)
        }
    }

    private fun MutableSet<String>.addNotNull(value: String?) {
        if (!value.isNullOrBlank()) add(value)
    }

    private fun launcherPackage(): String? =
        context.packageManager
            .resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            ?.activityInfo?.packageName

    private fun dialerPackage(): String? =
        context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage

    private fun settingsPackage(): String? =
        context.packageManager.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)
            ?.activityInfo?.packageName

    private companion object {
        /** getPermissionControllerPackageName is not public API, so the names are listed here. */
        val PERMISSION_CONTROLLERS = setOf(
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
        )
    }

    private fun inputMethodPackage(): String? =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')
            ?.takeIf { it.isNotBlank() }
}

package dev.apoena.analogy.ui

import android.content.Context
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import dev.apoena.analogy.data.AnalogyState
import dev.apoena.analogy.enforcement.AnalogyAccessibilityService
import dev.apoena.analogy.enforcement.HomeNetworkMonitor

/**
 * Everything Analogy needs before it can enforce anything, read in one pass.
 *
 * Read once per resume and passed down, rather than checked inside each row: LazyColumn disposes
 * items that scroll out of view, so a `remember` inside a row re-runs on the way back and two
 * rows reading the same permission can disagree in the same frame.
 */
data class SetupStatus(
    val serviceEnabled: Boolean,
    val canDrawOverlay: Boolean,
    val canNotify: Boolean,
    val homeNetworkChosen: Boolean,
    val networkReadable: Boolean,
    val tagPaired: Boolean,
) {
    private val steps: List<Boolean>
        get() = listOf(serviceEnabled, canDrawOverlay, canNotify, homeNetworkChosen, networkReadable, tagPaired)

    val total: Int get() = steps.size

    val outstanding: Int get() = steps.count { !it }

    val isComplete: Boolean get() = outstanding == 0
}

fun readSetupStatus(context: Context, state: AnalogyState) = SetupStatus(
    serviceEnabled = AnalogyAccessibilityService.isEnabled(context),
    canDrawOverlay = Settings.canDrawOverlays(context),
    canNotify = NotificationManagerCompat.from(context).areNotificationsEnabled(),
    homeNetworkChosen = state.isHomeNetworkChosen,
    networkReadable = HomeNetworkMonitor.canReadSsid(context),
    tagPaired = state.isTagPaired,
)

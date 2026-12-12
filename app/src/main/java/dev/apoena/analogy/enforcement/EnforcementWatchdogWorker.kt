package dev.apoena.analogy.enforcement

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * The service cannot report its own absence, so something outside it has to notice. Runs whether
 * the service was switched off deliberately or killed by the system — the app cannot tell.
 */
class EnforcementWatchdogWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val notifications = Notifications(applicationContext)
        if (AnalogyAccessibilityService.isEnabled(applicationContext)) {
            notifications.clearNotEnforcing()
        } else {
            notifications.showNotEnforcing()
        }
        return Result.success()
    }
}

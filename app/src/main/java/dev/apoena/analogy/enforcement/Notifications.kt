package dev.apoena.analogy.enforcement

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dev.apoena.analogy.R
import dev.apoena.analogy.ui.MainActivity

class Notifications(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_BALANCE, "Balance", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "Minutes remaining while Restriction is active" }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_WARNING, "Running out", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Heads-up when five minutes remain" }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_TAMPER, "Not enforcing", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Shown when Analogy cannot enforce Restriction" }
        )
    }

    fun showBalance(minutesRemaining: Int) = notify(
        ID_BALANCE,
        base(CHANNEL_BALANCE)
            .setContentTitle("$minutesRemaining min left")
            .setContentText("Scan the Tag for more.")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build(),
    )

    fun clearBalance() = manager.cancel(ID_BALANCE)

    fun showWarning(minutesRemaining: Int) = notify(
        ID_WARNING,
        base(CHANNEL_WARNING)
            .setContentTitle("$minutesRemaining minutes left")
            .setContentText("Time to wrap up, or walk to the Tag.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build(),
    )

    fun clearWarning() = manager.cancel(ID_WARNING)

    fun showNotEnforcing() = notify(
        ID_TAMPER,
        base(CHANNEL_TAMPER)
            .setContentTitle("Analogy is not enforcing")
            .setContentText("The accessibility service is off. Tap to turn it back on.")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build(),
    )

    fun clearNotEnforcing() = manager.cancel(ID_TAMPER)

    private fun base(channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentIntent(
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
        )

    /** Posting throws if POST_NOTIFICATIONS was declined; that must not take the service down. */
    private fun notify(id: Int, notification: Notification) {
        runCatching { manager.notify(id, notification) }
    }

    companion object {
        private const val CHANNEL_BALANCE = "balance"
        private const val CHANNEL_WARNING = "warning"
        private const val CHANNEL_TAMPER = "tamper"
        private const val ID_BALANCE = 101
        private const val ID_WARNING = 102
        private const val ID_TAMPER = 103

        const val WARNING_THRESHOLD_MINUTES = 5
    }
}

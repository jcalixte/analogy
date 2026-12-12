package dev.apoena.analogy

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.apoena.analogy.enforcement.EnforcementWatchdogWorker
import java.util.concurrent.TimeUnit

class AnalogyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "enforcement-watchdog",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<EnforcementWatchdogWorker>(15, TimeUnit.MINUTES).build(),
        )
    }
}

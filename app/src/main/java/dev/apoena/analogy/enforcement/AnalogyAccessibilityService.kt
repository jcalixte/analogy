package dev.apoena.analogy.enforcement

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.content.IntentFilter
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import dev.apoena.analogy.BuildConfig
import dev.apoena.analogy.data.AnalogyState
import dev.apoena.analogy.data.AnalogyStore
import dev.apoena.analogy.data.SafetyFloor
import dev.apoena.analogy.domain.Conditions
import dev.apoena.analogy.domain.Enforcement
import dev.apoena.analogy.domain.Ledger
import dev.apoena.analogy.domain.TAMPER_GAP_THRESHOLD_MILLIS
import dev.apoena.analogy.domain.TamperEntry
import dev.apoena.analogy.domain.dayOf
import dev.apoena.analogy.domain.enforce
import dev.apoena.analogy.domain.isHomeEcho
import dev.apoena.analogy.domain.needsDayGrant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * Watches which app is in the foreground, spends the Balance while a Blocked App is on screen,
 * and raises the Block Screen when it runs out.
 */
class AnalogyAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var store: AnalogyStore
    private lateinit var safetyFloor: SafetyFloor
    private lateinit var notifications: Notifications
    private lateinit var blockScreen: BlockScreen
    private lateinit var homeNetwork: HomeNetworkMonitor

    private var settings = AnalogyState()
    private var ledger = Ledger()
    private var foregroundPackage: String? = null
    private var joinedSsid: String? = null

    /** Derived, not cached: a Home Network added while already joined to it counts at once. */
    private val onHomeNetwork: Boolean get() = joinedSsid != null && joinedSsid in settings.homeSsids
    private var warned = false

    private lateinit var power: PowerManager
    private lateinit var keyguard: KeyguardManager

    /**
     * Asked for, never remembered. A flag kept in sync by broadcasts is only ever as correct as
     * the last broadcast that arrived, and one missed ACTION_SCREEN_OFF bills a sleeping phone.
     */
    private val screenOn: Boolean get() = power.isInteractive
    private val deviceUnlocked: Boolean get() = !keyguard.isKeyguardLocked

    private var leftPackage: String? = null
    private var leftAtElapsed = 0L

    private var ticker: Job? = null
    private var lastTickElapsed = 0L
    private var lastShownMinutes = -1
    private var lastEnforcement: Enforcement? = null

    private val launchableCache = mutableMapOf<String, Boolean>()

    /** Distinguishes tick lines from separate ticker runs, so a duplicate ticker is visible. */
    private var tickerSerial = 0

    /**
     * Only a prompt to re-decide: the state itself is read back from the system, not stored.
     * Screen on and a location toggle also re-read the SSID, which may have become readable.
     */
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            log("screen ${intent.action} ticker=${ticker?.isActive == true} balance=${ledger.balanceMillis}ms")
            if (intent.action == Intent.ACTION_SCREEN_OFF) persistLedger()
            if (intent.action == Intent.ACTION_SCREEN_ON ||
                intent.action == LocationManager.MODE_CHANGED_ACTION
            ) {
                homeNetwork.restart()
            }
            evaluate()
        }
    }

    /**
     * A Tag Scan is verified in TagScanActivity, which then tells the service. Because a Grant
     * sets rather than adds, the activity can also write the Grant to the store without any risk
     * of the two paths compounding.
     */
    private val grantReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            log("tag grant -> ${settings.grantSizeMinutes} min")
            ledger = ledger.granted(settings.grantSizeMinutes)
            warned = false
            notifications.clearWarning()
            persistLedger()
            evaluate()
        }
    }

    /** Debug builds only: drains the Balance so the Block Screen can be exercised on demand. */
    private val debugSpendReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            ledger = ledger.consumed(ledger.balanceMillis)
            persistLedger()
            evaluate()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        store = AnalogyStore(this)
        power = getSystemService(PowerManager::class.java)
        keyguard = getSystemService(KeyguardManager::class.java)
        safetyFloor = SafetyFloor(this)
        notifications = Notifications(this)
        blockScreen = BlockScreen(this) {
            val wentHome = BlockScreen.goHome(this)
            log("go home accepted=$wentHome fg=$foregroundPackage")
            // Going Home does not reliably produce a window event for the launcher, and until
            // one arrives the Block Screen sits on top of the home screen looking like a button
            // that did nothing. Forget the app rather than wait to be told we left it.
            if (wentHome) {
                leftPackage = foregroundPackage
                leftAtElapsed = SystemClock.elapsedRealtime()
                foregroundPackage = null
                evaluate()
            }
        }
        homeNetwork = HomeNetworkMonitor(this) { ssid ->
            joinedSsid = ssid
            evaluate()
        }

        val initial = store.stateNow()
        settings = initial
        ledger = initial.ledger
        log("service connected balance=${ledger.balanceMillis}ms day=${ledger.day} dayGrant=${ledger.dayGrantIssued}")
        recordTamperGap(initial.lastSeenAtEpochMillis)

        notifications.clearNotEnforcing()
        registerReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                // Unlocking changes what should be billed but changes no window, so without
                // this the meter waits for whatever event happens to come next.
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(LocationManager.MODE_CHANGED_ACTION)
            },
        )
        registerReceiver(grantReceiver, IntentFilter(ACTION_TAG_GRANT), RECEIVER_NOT_EXPORTED)
        if (BuildConfig.DEBUG) {
            registerReceiver(debugSpendReceiver, IntentFilter(ACTION_DEBUG_SPEND), RECEIVER_EXPORTED)
        }
        homeNetwork.start()

        scope.launch {
            store.state.collectLatest { latest ->
                settings = latest
                evaluate()
            }
        }
        scope.launch { heartbeat() }

        evaluate()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Our own overlay must never be mistaken for the foreground app, or showing the Block
        // Screen would immediately look like an Allowed App and tear it back down.
        if (pkg == packageName || pkg == foregroundPackage) {
            log("event ignored pkg=$pkg ticker=${ticker?.isActive == true}")
            return
        }
        if (isHomeEcho(pkg, leftPackage, SystemClock.elapsedRealtime() - leftAtElapsed)) {
            log("echo pkg=$pkg ignored on the way out")
            return
        }
        // A shade pulled down over a Blocked App is still time spent in that app.
        if (pkg in safetyFloor.systemSurfaces) {
            log("surface pkg=$pkg over $foregroundPackage ticker=${ticker?.isActive == true}")
            return
        }
        if (!isTrackable(pkg)) {
            log("event untrackable pkg=$pkg ticker=${ticker?.isActive == true}")
            return
        }
        log("foreground $foregroundPackage -> $pkg blocked=${isBlockedApp(pkg)}")
        foregroundPackage = pkg
        evaluate()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        log("service destroyed balance=${ledger.balanceMillis}ms")
        persistLedger()
        scope.launch { store.setLastSeenAt(System.currentTimeMillis()) }
        stopTicker()
        blockScreen.hide()
        notifications.clearWarning()
        homeNetwork.stop()
        runCatching { unregisterReceiver(screenReceiver) }
        runCatching { unregisterReceiver(grantReceiver) }
        runCatching { unregisterReceiver(debugSpendReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    private fun evaluate() {
        val today = dayOf(Instant.now(), ZoneId.systemDefault())
        if (ledger.day != today) log("day roll ${ledger.day} -> $today, balance wiped")
        ledger = ledger.rolledTo(today)
        val conditions = Conditions(
            onHomeNetwork = onHomeNetwork,
            screenOn = screenOn,
            foregroundIsBlockedApp = isBlockedApp(foregroundPackage),
            enforcementEnabled = settings.enforcementEnabled,
            deviceUnlocked = deviceUnlocked,
        )

        var enforcement = enforce(conditions, ledger)
        if (needsDayGrant(enforcement, ledger)) {
            log("day grant -> ${settings.grantSizeMinutes} min")
            ledger = ledger.dayGranted(settings.grantSizeMinutes)
            warned = false
            persistLedger()
            enforcement = enforce(conditions, ledger)
        }
        apply(enforcement)
    }

    private fun apply(enforcement: Enforcement) {
        if (enforcement != lastEnforcement) {
            lastEnforcement = enforcement
            log(
                "state $enforcement wifi=$onHomeNetwork screen=$screenOn unlocked=$deviceUnlocked " +
                    "fg=$foregroundPackage balance=${ledger.balanceMillis}ms"
            )
        }
        val wasShowing = blockScreen.isShowing
        if (enforcement.showBlockScreen) blockScreen.show() else blockScreen.hide()
        if (blockScreen.isShowing != wasShowing) {
            log("block screen ${if (blockScreen.isShowing) "shown" else "hidden"}")
        } else if (enforcement.showBlockScreen && !blockScreen.isShowing) {
            log("block screen refused to show")
        }

        if (enforcement.restrictionActive) {
            val minutes = ledger.balanceMinutesCeil
            lastShownMinutes = minutes
            if (!warned && minutes in 1..Notifications.WARNING_THRESHOLD_MINUTES) {
                warned = true
                notifications.showWarning(minutes)
            }
            if (minutes == 0) notifications.clearWarning()
        } else {
            lastShownMinutes = -1
        }

        if (enforcement.consuming) ensureTicker() else stopTicker()
    }

    private fun ensureTicker() {
        if (ticker?.isActive == true) return
        lastTickElapsed = SystemClock.elapsedRealtime()
        log("ticker start balance=${ledger.balanceMillis}ms fg=$foregroundPackage")
        val id = ++tickerSerial
        ticker = scope.launch {
            while (isActive) {
                delay(TICK_MILLIS)
                val now = SystemClock.elapsedRealtime()
                val delta = now - lastTickElapsed
                ledger = ledger.consumed(delta)
                lastTickElapsed = now
                if (delta > TICK_MILLIS * 2 || ledger.balanceMinutesCeil != lastShownMinutes) {
                    log(
                        "tick#$id delta=${delta}ms balance=${ledger.balanceMillis}ms " +
                            "shown=$lastShownMinutes fg=$foregroundPackage screen=$screenOn"
                    )
                }
                evaluate()
            }
        }
    }

    private fun stopTicker() {
        if (ticker != null) log("ticker stop balance=${ledger.balanceMillis}ms")
        ticker?.cancel()
        ticker = null
    }

    /**
     * Off unless the build was made with -PtraceClock=true. The trace names the apps in the
     * foreground, which is not something to record just because a build happens to be debuggable.
     */
    private fun log(message: String) {
        if (BuildConfig.DEBUG && BuildConfig.TRACE_CLOCK) Log.d(TAG, message)
    }

    private suspend fun heartbeat() {
        while (scope.isActive) {
            delay(HEARTBEAT_MILLIS)
            log(
                "heartbeat balance=${ledger.balanceMillis}ms ticker=${ticker?.isActive == true} " +
                    "fg=$foregroundPackage screen=$screenOn wifi=$onHomeNetwork"
            )
            store.setLastSeenAt(System.currentTimeMillis())
            store.saveLedger(ledger)
        }
    }

    private fun persistLedger() {
        val snapshot = ledger
        scope.launch { store.saveLedger(snapshot) }
    }

    /**
     * A gap since the last heartbeat means the app could not enforce Restriction — whether that
     * was a deliberate disable or a battery manager is not knowable from here.
     */
    private fun recordTamperGap(lastSeenAt: Long?) {
        if (lastSeenAt == null) return
        val now = System.currentTimeMillis()
        if (now - lastSeenAt < TAMPER_GAP_THRESHOLD_MILLIS) return
        scope.launch { store.appendTamperEntry(TamperEntry(lastSeenAt, now)) }
    }

    private fun isBlockedApp(pkg: String?): Boolean {
        if (pkg == null) return false
        if (pkg in safetyFloor.packages) return false
        return pkg !in settings.allowedApps
    }

    /**
     * Guards against system surfaces that fire window events but are not apps you can open.
     *
     * Safety-floor packages are always trackable: the Pixel Launcher has no LAUNCHER-category
     * activity, so a launch-intent check alone drops it — and then going Home never updates the
     * foreground app, leaving the Block Screen pinned over the home screen forever.
     */
    private fun isTrackable(pkg: String): Boolean =
        pkg in safetyFloor.packages || launchableCache.getOrPut(pkg) {
            packageManager.getLaunchIntentForPackage(pkg) != null
        }

    companion object {
        private const val TAG = "AnalogyClock"
        private const val TICK_MILLIS = 1_000L
        private const val HEARTBEAT_MILLIS = 60_000L

        const val ACTION_TAG_GRANT = "dev.apoena.analogy.TAG_GRANT"
        const val ACTION_DEBUG_SPEND = "dev.apoena.analogy.DEBUG_SPEND"

        fun broadcastGrant(context: Context) {
            context.sendBroadcast(
                Intent(ACTION_TAG_GRANT).setPackage(context.packageName)
            )
        }

        /**
         * Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES reads back null on Android 17, so the
         * enabled-service list has to come from AccessibilityManager rather than the setting.
         */
        fun isEnabled(context: Context): Boolean =
            context.getSystemService(AccessibilityManager::class.java)
                ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                ?.any { it.resolveInfo?.serviceInfo?.packageName == context.packageName }
                ?: false
    }
}

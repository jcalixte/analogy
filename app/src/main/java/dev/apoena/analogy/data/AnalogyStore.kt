package dev.apoena.analogy.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.apoena.analogy.domain.AllowedApps
import dev.apoena.analogy.domain.GRANT_SIZE_DEFAULT_MINUTES
import dev.apoena.analogy.domain.Ledger
import dev.apoena.analogy.domain.TamperEntry
import dev.apoena.analogy.domain.clampGrantSize
import dev.apoena.analogy.domain.decodeTamperLog
import dev.apoena.analogy.domain.encodeTamperLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "analogy")

data class AnalogyState(
    val homeSsids: Set<String> = emptySet(),
    val allowedApps: AllowedApps = AllowedApps(),
    val grantSizeMinutes: Int = GRANT_SIZE_DEFAULT_MINUTES,
    val tagUid: String? = null,
    val tagSecret: String? = null,
    val ledger: Ledger = Ledger(),
    val enforcementEnabled: Boolean = true,
    val pausedAtEpochMillis: Long? = null,
    val tamperLog: List<TamperEntry> = emptyList(),
    val lastSeenAtEpochMillis: Long? = null,
) {
    val isTagPaired: Boolean get() = tagUid != null && tagSecret != null
    val isHomeNetworkChosen: Boolean get() = homeSsids.isNotEmpty()
}

class AnalogyStore(context: Context) {

    private val store = context.applicationContext.dataStore

    val state: Flow<AnalogyState> = store.data.map { it.toState() }

    fun stateNow(): AnalogyState = runBlocking { state.first() }

    suspend fun setHomeSsids(ssids: Set<String>) = store.edit {
        it[Keys.HOME_SSIDS] = ssids.map(String::trim).filter(String::isNotEmpty).toSet()
        it.remove(Keys.LEGACY_HOME_SSID)
    }

    suspend fun setAllowed(packageName: String, allowed: Boolean) = store.edit { prefs ->
        val next = prefs.allowedApps().with(packageName, allowed)
        prefs[Keys.ALLOWED_PACKAGES] = next.ticked
        prefs[Keys.UNTICKED_DEFAULTS] = next.unticked
    }

    suspend fun setGrantSizeMinutes(minutes: Int) =
        store.edit { it[Keys.GRANT_SIZE] = clampGrantSize(minutes) }

    suspend fun pairTag(uid: String, secret: String) = store.edit {
        it[Keys.TAG_UID] = uid
        it[Keys.TAG_SECRET] = secret
    }

    suspend fun saveLedger(ledger: Ledger) = store.edit {
        it[Keys.BALANCE_MILLIS] = ledger.balanceMillis
        it[Keys.DAY_GRANT_ISSUED] = ledger.dayGrantIssued
        ledger.day?.let { day -> it[Keys.LEDGER_DAY] = day.toString() }
    }

    /** Switching off opens a Tamper Log entry; switching on closes it. */
    suspend fun setEnforcementEnabled(enabled: Boolean, nowEpochMillis: Long) = store.edit { prefs ->
        prefs[Keys.ENFORCEMENT_ENABLED] = enabled
        if (!enabled) {
            prefs[Keys.PAUSED_AT] = nowEpochMillis
        } else {
            prefs[Keys.PAUSED_AT]?.let { pausedAt ->
                val existing = decodeTamperLog(prefs[Keys.TAMPER_LOG].orEmpty())
                prefs[Keys.TAMPER_LOG] =
                    encodeTamperLog(existing + TamperEntry(pausedAt, nowEpochMillis))
            }
            prefs.remove(Keys.PAUSED_AT)
        }
    }

    suspend fun setLastSeenAt(epochMillis: Long) =
        store.edit { it[Keys.LAST_SEEN_AT] = epochMillis }

    suspend fun appendTamperEntry(entry: TamperEntry) = store.edit { prefs ->
        val existing = decodeTamperLog(prefs[Keys.TAMPER_LOG].orEmpty())
        prefs[Keys.TAMPER_LOG] = encodeTamperLog(existing + entry)
    }

    private fun Preferences.toState() = AnalogyState(
        homeSsids = homeSsids(),
        allowedApps = allowedApps(),
        grantSizeMinutes = clampGrantSize(this[Keys.GRANT_SIZE] ?: GRANT_SIZE_DEFAULT_MINUTES),
        tagUid = this[Keys.TAG_UID],
        tagSecret = this[Keys.TAG_SECRET],
        ledger = Ledger(
            balanceMillis = this[Keys.BALANCE_MILLIS] ?: 0L,
            day = this[Keys.LEDGER_DAY]?.let(LocalDate::parse),
            dayGrantIssued = this[Keys.DAY_GRANT_ISSUED] ?: false,
        ),
        enforcementEnabled = this[Keys.ENFORCEMENT_ENABLED] ?: true,
        pausedAtEpochMillis = this[Keys.PAUSED_AT],
        tamperLog = decodeTamperLog(this[Keys.TAMPER_LOG].orEmpty()),
        lastSeenAtEpochMillis = this[Keys.LAST_SEEN_AT],
    )

    /** Before there could be several, the one Home Network lived under its own key. */
    private fun Preferences.homeSsids(): Set<String> =
        (this[Keys.HOME_SSIDS] ?: setOfNotNull(this[Keys.LEGACY_HOME_SSID]))
            .filterNot(String::isBlank).toSet()

    private fun Preferences.allowedApps() = AllowedApps(
        ticked = this[Keys.ALLOWED_PACKAGES].orEmpty(),
        unticked = this[Keys.UNTICKED_DEFAULTS].orEmpty(),
    )

    private object Keys {
        val LEGACY_HOME_SSID = stringPreferencesKey("home_ssid")
        val HOME_SSIDS = stringSetPreferencesKey("home_ssids")
        val ALLOWED_PACKAGES = stringSetPreferencesKey("allowed_packages")
        val UNTICKED_DEFAULTS = stringSetPreferencesKey("unticked_default_packages")
        val GRANT_SIZE = intPreferencesKey("grant_size_minutes")
        val TAG_UID = stringPreferencesKey("tag_uid")
        val TAG_SECRET = stringPreferencesKey("tag_secret")
        val BALANCE_MILLIS = longPreferencesKey("balance_millis")
        val LEDGER_DAY = stringPreferencesKey("ledger_day")
        val DAY_GRANT_ISSUED = booleanPreferencesKey("day_grant_issued")
        val ENFORCEMENT_ENABLED = booleanPreferencesKey("enforcement_enabled")
        val PAUSED_AT = longPreferencesKey("paused_at")
        val TAMPER_LOG = stringPreferencesKey("tamper_log")
        val LAST_SEEN_AT = longPreferencesKey("last_seen_at")
    }
}

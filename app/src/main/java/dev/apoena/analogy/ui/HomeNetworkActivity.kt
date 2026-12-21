package dev.apoena.analogy.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.apoena.analogy.data.AnalogyState
import dev.apoena.analogy.data.AnalogyStore
import kotlinx.coroutines.launch

/** What stands between this screen and a list of nearby networks. */
enum class NearbyAccess { READY, PERMISSION_MISSING, LOCATION_OFF }

/**
 * One list, filtered as you type, where every ticked network is a Home Network. The network you
 * are on now leads it and is pre-ticked on first setup, because that is the answer in every real
 * setup; a second home or a holiday rental is one more tick.
 *
 * Listing nearby networks costs ACCESS_FINE_LOCATION and a system location toggle, so the screen
 * has to say so explicitly when either is missing — getScanResults returns an empty list rather
 * than an error, which would otherwise look like "there are no networks".
 */
class HomeNetworkActivity : ComponentActivity() {

    private val store by lazy { AnalogyStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        analogyEdgeToEdge()
        setContent {
            AnalogyTheme {
                val state by store.state.collectAsStateWithLifecycle(initialValue = AnalogyState())
                // Both ways out of a missing-access notice leave this screen and come back, so
                // access and the scan are read again on every return.
                var refresh by remember { mutableIntStateOf(0) }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
                val permission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { refresh++ }

                val access = remember(refresh) { nearbyAccess() }
                val connected = remember(refresh) { currentSsid() }
                val nearby = remember(refresh) { scanResults() }
                // Only an edit is held here, so the saved set still arrives after the first frame
                // and a trip to location settings does not undo the ticks made before it.
                var draft by rememberSaveable { mutableStateOf<List<String>?>(null) }
                val ticked = draft?.toSet() ?: state.homeSsids.ifEmpty { setOfNotNull(connected) }

                HomeNetworkScreen(
                    ticked = ticked,
                    connected = connected,
                    homes = state.homeSsids.sorted(),
                    nearby = nearby,
                    access = access,
                    onToggle = { ssid ->
                        draft = ArrayList(if (ssid in ticked) ticked - ssid else ticked + ssid)
                    },
                    onConfirm = {
                        lifecycleScope.launch {
                            store.setHomeSsids(ticked)
                            finish()
                        }
                    },
                    onGrantPermission = {
                        permission.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.NEARBY_WIFI_DEVICES,
                            )
                        )
                    },
                    onOpenLocationSettings = {
                        startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    },
                    onBack = ::finish,
                )
            }
        }
    }

    private fun nearbyAccess(): NearbyAccess = when {
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED -> NearbyAccess.PERMISSION_MISSING
        getSystemService(LocationManager::class.java)?.isLocationEnabled != true ->
            NearbyAccess.LOCATION_OFF
        else -> NearbyAccess.READY
    }

    private fun currentSsid(): String? = runCatching {
        @Suppress("DEPRECATION")
        getSystemService(WifiManager::class.java)?.connectionInfo?.ssid
            ?.removeSurrounding("\"")
            ?.takeUnless { it.isBlank() || it == WifiManager.UNKNOWN_SSID }
    }.getOrNull()

    private fun scanResults(): List<String> = runCatching {
        val wifi = getSystemService(WifiManager::class.java) ?: return emptyList()
        @Suppress("DEPRECATION")
        wifi.startScan()
        @Suppress("DEPRECATION")
        wifi.scanResults.mapNotNull { it.SSID?.takeIf(String::isNotBlank) }.distinct()
            .sortedBy(String::lowercase)
    }.getOrDefault(emptyList())

    companion object {
        fun intent(context: Context) = Intent(context, HomeNetworkActivity::class.java)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeNetworkScreen(
    ticked: Set<String>,
    connected: String?,
    homes: List<String>,
    nearby: List<String>,
    access: NearbyAccess,
    onToggle: (String) -> Unit,
    onConfirm: () -> Unit,
    onGrantPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    // A typed name, once ticked, has to survive the filter being cleared.
    val choices = remember(connected, homes, ticked, nearby, query) {
        networkChoices(connected, homes, (ticked - homes.toSet()).sorted() + nearby, query)
    }

    ScreenFrame {
        Column(Modifier.fillMaxSize()) {
            BackBar(onBack)
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                item {
                    ScreenTitle(
                        title = "Home Networks",
                        lede = "Restriction is active whenever you are joined to any network ticked here. " +
                            "Going away? Tick the Wi-Fi where you are staying.",
                        modifier = Modifier.padding(horizontal = Space.gutter),
                    )
                }
                stickyHeader {
                    Box(
                        Modifier
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = Space.gutter)
                            .padding(bottom = Space.md),
                    ) {
                        FilterField(query, { query = it }, placeholder = "Filter, or type a name")
                    }
                }
                items(choices, key = { it.ssid }) { choice ->
                    NetworkRow(
                        ssid = choice.ssid,
                        note = when (choice.note) {
                            NetworkChoice.Note.CONNECTED -> "You are joined to this now"
                            NetworkChoice.Note.HOME -> "A Home Network"
                            NetworkChoice.Note.TYPED -> "Not in the list. Use this exact name"
                            null -> null
                        },
                        ticked = choice.ssid in ticked,
                        onClick = { onToggle(choice.ssid) },
                    )
                    Hairline(Modifier.padding(horizontal = Space.gutter))
                }
                if (choices.isEmpty()) {
                    item {
                        Text(
                            "No networks to show. Type a network's name above to use it.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.lg),
                        )
                    }
                }
                if (access != NearbyAccess.READY) {
                    item {
                        val notice = Modifier.padding(horizontal = Space.gutter, vertical = Space.lg)
                        when (access) {
                            NearbyAccess.PERMISSION_MISSING -> Notice(
                                title = "Nearby networks are hidden",
                                text = "Android only lists them for an app allowed to see your location.",
                                modifier = notice,
                            ) { QuietButton("Allow", onGrantPermission) }
                            else -> Notice(
                                title = "Nearby networks are hidden",
                                text = "Android only lists them while system location is switched on.",
                                modifier = notice,
                            ) { QuietButton("Open location settings", onOpenLocationSettings) }
                        }
                    }
                }
            }
            PrimaryButton(
                text = when (ticked.size) {
                    0 -> "Tick a network"
                    1 -> "Use ${ticked.single()}"
                    else -> "Use these ${ticked.size} networks"
                },
                onClick = onConfirm,
                enabled = ticked.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = Space.lg),
            )
        }
    }
}

@Composable
private fun NetworkRow(ssid: String, note: String?, ticked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = ticked, role = Role.Checkbox, onValueChange = { onClick() })
            .heightIn(min = Size.row)
            .padding(horizontal = Space.gutter, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.lg),
    ) {
        Checkbox(checked = ticked, onCheckedChange = null)
        Column {
            Text(ssid, style = MaterialTheme.typography.bodyLarge)
            if (note != null) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

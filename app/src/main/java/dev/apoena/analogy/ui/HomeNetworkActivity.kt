package dev.apoena.analogy.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.apoena.analogy.data.AnalogyStore
import kotlinx.coroutines.launch

/**
 * The network you are on now is pre-selected, because that is the answer in every real setup.
 * The full scan list below it costs ACCESS_FINE_LOCATION and a system location toggle, so the
 * screen has to say so explicitly when location is off — getScanResults returns an empty list
 * rather than an error, which would otherwise look like "there are no networks".
 */
class HomeNetworkActivity : ComponentActivity() {

    private val store by lazy { AnalogyStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AnalogyTheme {
                val state by store.state.collectAsStateWithLifecycle(
                    initialValue = dev.apoena.analogy.data.AnalogyState()
                )
                var chosen by remember(state.homeSsid) {
                    mutableStateOf(state.homeSsid ?: currentSsid().orEmpty())
                }
                Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
                    Screen(
                        chosen = chosen,
                        current = currentSsid(),
                        onChoose = { chosen = it },
                        onConfirm = {
                            lifecycleScope.launch {
                                store.setHomeSsid(chosen.trim())
                                finish()
                            }
                        },
                    )
                }
            }
        }
    }

    @Composable
    private fun Screen(
        chosen: String,
        current: String?,
        onChoose: (String) -> Unit,
        onConfirm: () -> Unit,
    ) {
        val permission = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { }
        val locationOn = remember { isLocationEnabled() }
        val nearby = remember(locationOn) { scanResults() }

        LazyColumn(Modifier.fillMaxSize().padding(20.dp)) {
            item {
                Text("Home Network", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Restriction is active whenever you are joined to this network.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
                )
            }
            if (current != null) {
                item {
                    Card(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                        NetworkRow(
                            ssid = current,
                            label = "you are connected to this now",
                            selected = chosen == current,
                            onClick = { onChoose(current) },
                        )
                    }
                }
            }
            item {
                Text(
                    "Other networks",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            if (!locationOn) {
                item {
                    Column {
                        Text("Nearby networks need system location switched on.")
                        Button(
                            onClick = {
                                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            },
                            modifier = Modifier.padding(top = 8.dp),
                        ) { Text("Open location settings") }
                        Button(
                            onClick = {
                                permission.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.NEARBY_WIFI_DEVICES,
                                    )
                                )
                            },
                            modifier = Modifier.padding(top = 8.dp),
                        ) { Text("Grant permissions") }
                    }
                }
            }
            items(nearby.filter { it != current }) { ssid ->
                NetworkRow(
                    ssid = ssid,
                    label = null,
                    selected = chosen == ssid,
                    onClick = { onChoose(ssid) },
                )
                HorizontalDivider()
            }
            item {
                TextField(
                    value = chosen,
                    onValueChange = onChoose,
                    label = { Text("Network name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                )
                Button(
                    onClick = onConfirm,
                    enabled = chosen.isNotBlank(),
                    modifier = Modifier.padding(top = 16.dp),
                ) { Text("Use this network") }
            }
        }
    }

    @Composable
    private fun NetworkRow(ssid: String, label: String?, selected: Boolean, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Column(Modifier.padding(start = 8.dp)) {
                Text(ssid, style = MaterialTheme.typography.bodyLarge)
                if (label != null) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    private fun isLocationEnabled(): Boolean =
        getSystemService(LocationManager::class.java)?.isLocationEnabled == true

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
        wifi.scanResults.mapNotNull { it.SSID?.takeIf(String::isNotBlank) }.distinct().sorted()
    }.getOrDefault(emptyList())

    companion object {
        fun intent(context: Context) = Intent(context, HomeNetworkActivity::class.java)
    }
}

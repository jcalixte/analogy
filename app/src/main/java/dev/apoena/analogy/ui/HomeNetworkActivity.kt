package dev.apoena.analogy.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.apoena.analogy.data.AnalogyStore
import kotlinx.coroutines.launch

/**
 * One list, filtered as you type. The network you are on now leads it and is pre-selected,
 * because that is the answer in every real setup.
 *
 * Listing nearby networks costs ACCESS_FINE_LOCATION and a system location toggle, so the screen
 * has to say so explicitly when location is off — getScanResults returns an empty list rather
 * than an error, which would otherwise look like "there are no networks".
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
                val connected = remember { currentSsid() }
                var chosen by remember(state.homeSsid) {
                    mutableStateOf(state.homeSsid ?: connected.orEmpty())
                }
                Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
                    Screen(
                        chosen = chosen,
                        connected = connected,
                        home = state.homeSsid?.takeUnless(String::isBlank),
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
        connected: String?,
        home: String?,
        onChoose: (String) -> Unit,
        onConfirm: () -> Unit,
    ) {
        val permission = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { }
        val locationOn = remember { isLocationEnabled() }
        val nearby = remember(locationOn) { scanResults() }
        var query by rememberSaveable { mutableStateOf("") }
        val choices = remember(connected, home, nearby, query) {
            networkChoices(connected, home, nearby, query)
        }
        val keyboard = LocalSoftwareKeyboardController.current

        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Text(
                "Home Network",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(
                "Restriction is active whenever you are joined to this network.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Filter networks") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear filter")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(choices, key = { it.ssid }) { choice ->
                    NetworkRow(
                        ssid = choice.ssid,
                        label = when (choice.note) {
                            NetworkChoice.Note.CONNECTED -> "you are connected to this now"
                            NetworkChoice.Note.HOME -> "your Home Network"
                            NetworkChoice.Note.TYPED -> "not in the list — use this exact name"
                            null -> null
                        },
                        selected = chosen == choice.ssid,
                        onClick = { onChoose(choice.ssid) },
                    )
                    HorizontalDivider()
                }
                if (choices.isEmpty()) {
                    item {
                        Text(
                            "No networks to show. Type a network's name above to use it.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    }
                }
                if (!locationOn) {
                    item {
                        Column(Modifier.padding(top = 16.dp)) {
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
            }
            Button(
                onClick = onConfirm,
                enabled = chosen.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            ) {
                Text(
                    if (chosen.isBlank()) "Choose a network" else "Use ${chosen.trim()}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    @Composable
    private fun NetworkRow(ssid: String, label: String?, selected: Boolean, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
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
        wifi.scanResults.mapNotNull { it.SSID?.takeIf(String::isNotBlank) }.distinct()
            .sortedBy(String::lowercase)
    }.getOrDefault(emptyList())

    companion object {
        fun intent(context: Context) = Intent(context, HomeNetworkActivity::class.java)
    }
}

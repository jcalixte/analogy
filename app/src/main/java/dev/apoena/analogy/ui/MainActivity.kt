package dev.apoena.analogy.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.apoena.analogy.R
import dev.apoena.analogy.data.AnalogyState
import dev.apoena.analogy.data.AnalogyStore
import dev.apoena.analogy.domain.GRANT_SIZE_CEILING_MINUTES
import dev.apoena.analogy.domain.GRANT_SIZE_FLOOR_MINUTES
import dev.apoena.analogy.domain.TamperEntry
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    private val store by lazy { AnalogyStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AnalogyTheme {
                val state by store.state.collectAsStateWithLifecycle(initialValue = AnalogyState())
                var refresh by remember { mutableIntStateOf(0) }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
                val setup = remember(refresh, state) { readSetupStatus(this, state) }

                Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item {
                            Row(
                                Modifier.fillMaxWidth().padding(top = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Analogy",
                                    style = MaterialTheme.typography.headlineLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { startActivity(AboutActivity.intent(this@MainActivity)) }) {
                                    Text(stringResource(R.string.about))
                                }
                            }
                        }
                        item { MasterSwitch(state, setup) }
                        item { BalanceCard(state) }
                        item { GrantSizeCard(state) }
                        item { AppsCard(state) }
                        item { SetupEntry(setup) }
                        item {
                            Text(
                                "Tamper log",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                            if (state.tamperLog.isEmpty()) {
                                Text(
                                    "Nothing recorded. Analogy has been enforcing the whole time.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(state.tamperLog.reversed()) { TamperRow(it) }
                        item { Text("", modifier = Modifier.padding(bottom = 24.dp)) }
                    }
                }
            }
        }
    }

    /**
     * The one control that matters, and deliberately a one-tap bypass. Switching off is recorded
     * in the Tamper Log rather than prevented — the app records, it does not resist.
     */
    @Composable
    private fun MasterSwitch(state: AnalogyState, setup: SetupStatus) {
        val serviceEnabled = setup.serviceEnabled
        val on = serviceEnabled && state.enforcementEnabled
        Button(
            onClick = {
                if (!serviceEnabled) {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                } else {
                    lifecycleScope.launch {
                        store.setEnforcementEnabled(
                            enabled = !state.enforcementEnabled,
                            nowEpochMillis = System.currentTimeMillis(),
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(84.dp),
            colors = if (on) ButtonDefaults.buttonColors()
            else ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
            Column {
                Text(
                    if (on) "Analogy is on" else "Analogy is off",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    when {
                        !serviceEnabled -> "Tap to turn the accessibility service on"
                        on -> "Tap to switch off"
                        else -> "Tap to switch on"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    @Composable
    private fun BalanceCard(state: AnalogyState) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "${state.ledger.balanceMinutesCeil} min",
                    style = MaterialTheme.typography.displayMedium,
                )
                Text(
                    if (state.ledger.isSpent) "Scan the tag for more."
                    else "of Balance remaining.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Home Network: ${state.homeSsid ?: "not chosen"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }

    @Composable
    private fun SetupEntry(setup: SetupStatus) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("Setup", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (setup.isComplete) "Everything Analogy needs is in place."
                    else "${setup.outstanding} still to do — Analogy cannot enforce anything yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (setup.isComplete) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Button(
                    onClick = { startActivity(SetupActivity.intent(this@MainActivity)) },
                    modifier = Modifier.padding(top = 12.dp),
                ) { Text(if (setup.isComplete) "Review setup" else "Finish setup") }
            }
        }
    }

    @Composable
    private fun GrantSizeCard(state: AnalogyState) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("Grant Size", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${state.grantSizeMinutes} minutes per Grant",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Slider(
                    value = state.grantSizeMinutes.toFloat(),
                    onValueChange = { lifecycleScope.launch { store.setGrantSizeMinutes(it.toInt()) } },
                    valueRange = GRANT_SIZE_FLOOR_MINUTES.toFloat()..GRANT_SIZE_CEILING_MINUTES.toFloat(),
                    steps = (GRANT_SIZE_CEILING_MINUTES - GRANT_SIZE_FLOOR_MINUTES) / 5 - 1,
                )
            }
        }
    }

    @Composable
    private fun AppsCard(state: AnalogyState) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("Apps", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${state.allowedApps.ticked.size} Allowed Apps, plus dev.apoena apps by default. " +
                        "Everything else is blocked.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Button(
                    onClick = { startActivity(AllowedAppsActivity.intent(this@MainActivity)) },
                    modifier = Modifier.padding(top = 12.dp),
                ) { Text("Choose Allowed Apps") }
            }
        }
    }

    @Composable
    private fun TamperRow(entry: TamperEntry) {
        val minutes = TimeUnit.MILLISECONDS.toMinutes(entry.durationMillis)
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text(
                "${format(entry.fromEpochMillis)} → ${format(entry.toEpochMillis)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "not enforcing for $minutes min",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFE39A8E),
            )
        }
    }

    private fun format(epochMillis: Long): String =
        FORMATTER.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

    private companion object {
        val FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM HH:mm")
    }
}

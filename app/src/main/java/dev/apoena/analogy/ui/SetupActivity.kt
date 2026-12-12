package dev.apoena.analogy.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.apoena.analogy.data.AnalogyState
import dev.apoena.analogy.data.AnalogyStore

/** The prerequisites, on their own screen so the main screen can stay about time and apps. */
class SetupActivity : ComponentActivity() {

    private val store by lazy { AnalogyStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AnalogyTheme {
                val state by store.state.collectAsStateWithLifecycle(initialValue = AnalogyState())
                var refresh by remember { mutableIntStateOf(0) }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
                val setup = remember(refresh, state) { readSetupStatus(this, state) }

                val notifications = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { refresh++ }

                Surface(
                    Modifier.fillMaxSize().safeDrawingPadding(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    ) {
                        Text("Setup", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            if (setup.isComplete) "Analogy has everything it needs."
                            else "${setup.outstanding} still to do before Analogy can enforce anything.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                        )

                        SetupRow("Enforcement service", setup.serviceEnabled, "Turn on") {
                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                        SetupRow("Draw the Block Screen", setup.canDrawOverlay, "Allow") {
                            startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:$packageName"),
                                )
                            )
                        }
                        SetupRow("Show the Balance", setup.canNotify, "Allow") {
                            // Requesting POST_NOTIFICATIONS is silent once it is granted, and
                            // silent again after two refusals, so the button would do nothing in
                            // exactly the states you would tap it. The settings screen always
                            // opens and can toggle it either way.
                            if (setup.canNotify) openNotificationSettings()
                            else notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        SetupRow("Home Network", setup.homeNetworkChosen, "Choose") {
                            startActivity(HomeNetworkActivity.intent(this@SetupActivity))
                        }
                        SetupRow("Tag", setup.tagPaired, "Pair") {
                            startActivity(Intent(this@SetupActivity, TagPairingActivity::class.java))
                        }
                    }
                }
            }
        }
    }

    private fun openNotificationSettings() {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        )
    }

    @Composable
    private fun SetupRow(label: String, done: Boolean, action: String, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (done) "✓" else "•",
                color = if (done) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error,
            )
            Text(label, modifier = Modifier.padding(start = 12.dp).weight(1f))
            // Done rows stay actionable: pairing a replacement Tag or moving house has to be
            // reachable, and hiding the button once the tick appears makes both impossible.
            TextButton(onClick = onClick) { Text(if (done) "Change" else action) }
        }
    }

    companion object {
        fun intent(context: Context) = Intent(context, SetupActivity::class.java)
    }
}

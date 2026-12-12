package dev.apoena.analogy.ui

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.apoena.analogy.data.AnalogyState
import dev.apoena.analogy.data.AnalogyStore
import dev.apoena.analogy.data.SafetyFloor
import dev.apoena.analogy.domain.isAllowedByDefault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: Drawable,
)

/**
 * Everything is a Blocked App until you tick it here — except the safety floor, which is fixed,
 * and dev.apoena apps, which start ticked.
 */
class AllowedAppsActivity : ComponentActivity() {

    private val store by lazy { AnalogyStore(this) }
    private val safetyFloor by lazy { SafetyFloor(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AnalogyTheme {
                val state by store.state.collectAsStateWithLifecycle(initialValue = AnalogyState())
                var apps by remember { mutableStateOf(emptyList<InstalledApp>()) }
                LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { loadApps() } }

                Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                        item {
                            Text(
                                "Allowed Apps",
                                style = MaterialTheme.typography.headlineMedium,
                                modifier = Modifier.padding(top = 20.dp),
                            )
                            Text(
                                "Allowed Apps never consume Balance and are never blocked. " +
                                    "Everything you leave unticked is a Blocked App. " +
                                    "dev.apoena apps start ticked.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                            )
                        }
                        items(apps, key = { it.packageName }) { app ->
                            val pinned = app.packageName in safetyFloor.packages
                            AppRow(
                                app = app,
                                allowed = pinned || app.packageName in state.allowedApps,
                                pinned = pinned,
                                onToggle = {
                                    val allowed = app.packageName in state.allowedApps
                                    lifecycleScope.launch {
                                        store.setAllowed(app.packageName, !allowed)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun AppRow(
        app: InstalledApp,
        allowed: Boolean,
        pinned: Boolean,
        onToggle: () -> Unit,
    ) {
        val bitmap = remember(app.packageName) { app.icon.toBitmap(96, 96).asImageBitmap() }
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = !pinned, onClick = onToggle)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(40.dp))
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text(app.label, style = MaterialTheme.typography.bodyLarge)
                val note = when {
                    pinned -> "always allowed"
                    isAllowedByDefault(app.packageName) -> "allowed by default"
                    else -> null
                }
                if (note != null) {
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Checkbox(checked = allowed, onCheckedChange = { onToggle() }, enabled = !pinned)
        }
    }

    private fun loadApps(): List<InstalledApp> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(launcherIntent, 0)
            .distinctBy { it.activityInfo.packageName }
            .map {
                InstalledApp(
                    packageName = it.activityInfo.packageName,
                    label = it.loadLabel(packageManager).toString(),
                    icon = it.loadIcon(packageManager),
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    companion object {
        fun intent(context: Context) = Intent(context, AllowedAppsActivity::class.java)
    }
}

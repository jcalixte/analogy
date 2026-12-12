package dev.apoena.analogy.ui

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.apoena.analogy.data.AnalogyState
import dev.apoena.analogy.data.AnalogyStore
import dev.apoena.analogy.data.SafetyFloor
import dev.apoena.analogy.domain.AllowedApps
import dev.apoena.analogy.domain.isAllowedByDefault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledApp(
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
        analogyEdgeToEdge()
        setContent {
            AnalogyTheme {
                val state by store.state.collectAsStateWithLifecycle(initialValue = AnalogyState())
                var apps by remember { mutableStateOf<List<InstalledApp>?>(null) }
                LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { loadApps() } }

                AllowedAppsScreen(
                    apps = apps,
                    allowed = state.allowedApps,
                    pinned = safetyFloor.packages,
                    onToggle = { packageName, allowed ->
                        lifecycleScope.launch { store.setAllowed(packageName, allowed) }
                    },
                    onBack = ::finish,
                )
            }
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

/** [apps] is null until the installed apps have been read. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllowedAppsScreen(
    apps: List<InstalledApp>?,
    allowed: AllowedApps,
    pinned: Set<String>,
    onToggle: (packageName: String, allowed: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(apps, query) {
        apps.orEmpty().filter { it.label.contains(query.trim(), ignoreCase = true) }
    }
    val allowedCount = apps.orEmpty().count { it.packageName in allowed || it.packageName in pinned }

    ScreenFrame {
        Column(Modifier.fillMaxSize()) {
            BackBar(onBack)
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    ScreenTitle(
                        title = "Allowed Apps",
                        lede = "Allowed Apps never consume Balance and are never blocked. " +
                            "Everything you leave unticked is a Blocked App. " +
                            "dev.apoena apps start ticked.",
                        modifier = Modifier.padding(horizontal = Space.gutter),
                    )
                }
                stickyHeader {
                    Column(
                        Modifier
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = Space.gutter)
                            .padding(bottom = Space.md),
                    ) {
                        FilterField(query, { query = it }, placeholder = "Filter apps")
                        if (apps != null) {
                            Text(
                                "$allowedCount allowed · ${apps.size - allowedCount} blocked",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = Space.md),
                            )
                        }
                    }
                }
                when {
                    apps == null -> item { Reading() }
                    shown.isEmpty() -> item {
                        Text(
                            "No app is called “${query.trim()}”.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.lg),
                        )
                    }
                    else -> items(shown, key = { it.packageName }) { app ->
                        val isPinned = app.packageName in pinned
                        val isAllowed = app.packageName in allowed
                        AppRow(
                            app = app,
                            allowed = isPinned || isAllowed,
                            pinned = isPinned,
                            onToggle = { onToggle(app.packageName, !isAllowed) },
                        )
                    }
                }
            }
        }
    }
}

private val AppIcon = 40.dp
private const val APP_ICON_PIXELS = 96
private val Spinner = 20.dp
private val SpinnerStroke = 2.dp

@Composable
private fun Reading() {
    Row(
        Modifier.padding(horizontal = Space.gutter, vertical = Space.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        CircularProgressIndicator(Modifier.size(Spinner), strokeWidth = SpinnerStroke)
        Text(
            "Reading installed apps…",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AppRow(
    app: InstalledApp,
    allowed: Boolean,
    pinned: Boolean,
    onToggle: () -> Unit,
) {
    val bitmap = remember(app.packageName) {
        app.icon.toBitmap(APP_ICON_PIXELS, APP_ICON_PIXELS).asImageBitmap()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = allowed, enabled = !pinned, role = Role.Checkbox) { onToggle() }
            .heightIn(min = Size.row)
            .padding(horizontal = Space.gutter, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.lg),
    ) {
        Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(AppIcon))
        Column(Modifier.weight(1f)) {
            Text(
                app.label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val note = when {
                pinned -> "Always allowed"
                isAllowedByDefault(app.packageName) -> "Allowed by default"
                else -> null
            }
            if (note != null) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Checkbox(checked = allowed, onCheckedChange = null, enabled = !pinned)
    }
}

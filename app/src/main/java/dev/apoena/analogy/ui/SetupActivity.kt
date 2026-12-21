package dev.apoena.analogy.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
        analogyEdgeToEdge()
        setContent {
            AnalogyTheme {
                val state by store.state.collectAsStateWithLifecycle(initialValue = AnalogyState())
                var refresh by remember { mutableIntStateOf(0) }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
                val setup = remember(refresh, state) { readSetupStatus(this, state) }

                val notifications = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { refresh++ }

                val location = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    // After two refusals, or approximate-only, Android answers without showing
                    // anything, so the tap would look dead. App info can grant precise location.
                    if (!granted) openAppSettings()
                    refresh++
                }

                SetupScreen(
                    setup = setup,
                    homeSsids = state.homeSsids,
                    onBack = ::finish,
                    onService = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                    onOverlay = {
                        startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName"),
                            )
                        )
                    },
                    onNotifications = {
                        // Requesting POST_NOTIFICATIONS is silent once it is granted, and
                        // silent again after two refusals, so the button would do nothing in
                        // exactly the states you would tap it. The settings screen always
                        // opens and can toggle it either way.
                        if (setup.canNotify) openNotificationSettings()
                        else notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    onHomeNetwork = { startActivity(HomeNetworkActivity.intent(this)) },
                    onNetworkName = {
                        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) !=
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            location.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        } else {
                            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        }
                    },
                    onTag = { startActivity(Intent(this, TagPairingActivity::class.java)) },
                )
            }
        }
    }

    private fun openAppSettings() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        )
    }

    private fun openNotificationSettings() {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        )
    }

    companion object {
        fun intent(context: Context) = Intent(context, SetupActivity::class.java)
    }
}

private class Step(
    val title: String,
    val detail: String,
    val done: Boolean,
    val action: String,
    val onClick: () -> Unit,
)

@Composable
fun SetupScreen(
    setup: SetupStatus,
    homeSsids: Set<String>,
    onBack: () -> Unit,
    onService: () -> Unit,
    onOverlay: () -> Unit,
    onNotifications: () -> Unit,
    onHomeNetwork: () -> Unit,
    onNetworkName: () -> Unit,
    onTag: () -> Unit,
) {
    val steps = listOf(
        Step(
            title = "Enforcement service",
            detail = if (setup.serviceEnabled) {
                "On. This is how Analogy sees which app is in the foreground."
            } else {
                "Accessibility, then Analogy. If the toggle is greyed out, open App info, " +
                    "then the menu, then Allow restricted settings."
            },
            done = setup.serviceEnabled,
            action = "Turn on",
            onClick = onService,
        ),
        Step(
            title = "Draw the Block Screen",
            detail = "Lets Analogy cover a Blocked App once the Balance is spent.",
            done = setup.canDrawOverlay,
            action = "Allow",
            onClick = onOverlay,
        ),
        Step(
            title = "Warn before it runs out",
            detail = "One notification when five minutes of Balance remain.",
            done = setup.canNotify,
            action = "Allow",
            onClick = onNotifications,
        ),
        Step(
            title = "Home Networks",
            detail = if (setup.homeNetworkChosen) {
                "${homeNetworkNames(homes = homeSsids, conjunction = "and")}. " +
                    "Restriction is active while you are joined to " +
                    (if (homeSsids.size == 1) "it." else "any of them.")
            } else {
                "Restriction is active only while you are joined to one."
            },
            done = setup.homeNetworkChosen,
            action = "Choose",
            onClick = onHomeNetwork,
        ),
        Step(
            title = "See the Wi-Fi name",
            detail = if (setup.networkReadable) {
                "Analogy can tell when you are joined to the Home Network."
            } else {
                "Android hides the name of the network you are on unless Analogy has precise " +
                    "location and system location is on. Without it, Restriction never starts."
            },
            done = setup.networkReadable,
            action = "Allow",
            onClick = onNetworkName,
        ),
        Step(
            title = "Tag",
            detail = if (setup.tagPaired) "Paired. Pairing another replaces it."
            else "The NFC tag you walk to for a Tag Grant.",
            done = setup.tagPaired,
            action = "Pair",
            onClick = onTag,
        ),
    )
    val next = steps.indexOfFirst { !it.done }

    ScreenFrame {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            BackBar(onBack)
            ScreenTitle(
                title = "Setup",
                lede = if (setup.isComplete) {
                    "Analogy has everything it needs."
                } else {
                    "${setup.total - setup.outstanding} of ${setup.total} in place. " +
                        "Analogy cannot enforce anything until they all are."
                },
                modifier = Modifier.padding(horizontal = Space.gutter),
            )
            steps.forEachIndexed { index, step ->
                Hairline()
                StepRow(number = index + 1, step = step, isNext = index == next)
            }
            Hairline()
        }
    }
}

/**
 * A step still to do carries its button under its explanation and the first of them carries the
 * filled one. A finished step keeps a quiet Change: pairing a replacement Tag or moving house has
 * to stay reachable after the tick appears.
 */
@Composable
private fun StepRow(number: Int, step: Step, isNext: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.sm).padding(vertical = Space.lg),
        verticalAlignment = Alignment.Top,
    ) {
        StepMarker(number, step.done)
        Column(Modifier.weight(1f).padding(start = Space.lg, end = Space.md)) {
            Text(step.title, style = MaterialTheme.typography.titleMedium)
            Text(
                step.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs),
            )
            if (!step.done) {
                val button = Modifier.padding(top = Space.md)
                if (isNext) PrimaryButton(step.action, step.onClick, button)
                else QuietButton(step.action, step.onClick, button)
            }
        }
        if (step.done) {
            TextButton(onClick = step.onClick) { Text("Change") }
        }
    }
}

private val MarkerSize = 28.dp
private val MarkerCheck = 18.dp
private val MarkerBorder = 1.5.dp

@Composable
private fun StepMarker(number: Int, done: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(MarkerSize)
            .then(
                if (done) Modifier.background(scheme.tertiary, CircleShape)
                else Modifier.border(MarkerBorder, scheme.outline, CircleShape)
            )
            .semantics { contentDescription = if (done) "Done" else "Step $number, to do" },
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = scheme.onTertiary,
                modifier = Modifier.size(MarkerCheck),
            )
        } else {
            Text(
                number.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

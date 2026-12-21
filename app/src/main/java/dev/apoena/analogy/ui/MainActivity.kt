package dev.apoena.analogy.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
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
import dev.apoena.analogy.enforcement.HomeNetworkMonitor
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val store by lazy { AnalogyStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        analogyEdgeToEdge()
        setContent {
            AnalogyTheme {
                val state by store.state.collectAsStateWithLifecycle(initialValue = AnalogyState())
                var refresh by remember { mutableIntStateOf(0) }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
                val setup = remember(refresh, state) { readSetupStatus(this, state) }

                MainScreen(
                    state = state,
                    setup = setup,
                    joinedSsid = rememberJoinedSsid(setup.networkReadable),
                    onAbout = { startActivity(AboutActivity.intent(this)) },
                    onSetup = { startActivity(SetupActivity.intent(this)) },
                    onAllowedApps = { startActivity(AllowedAppsActivity.intent(this)) },
                    onEnforcementSwitch = { flipEnforcementSwitch(state, setup) },
                    onGrantSize = { lifecycleScope.launch { store.setGrantSizeMinutes(it) } },
                )
            }
        }
    }

    /**
     * The one control that matters. Switching off costs a Tag Scan, the same walk as more time,
     * and still lands in the Tamper Log; switching back on is one tap. Before a Tag is paired
     * there is nothing to scan, and nothing is fully enforced yet either, so off is one tap too.
     */
    private fun flipEnforcementSwitch(state: AnalogyState, setup: SetupStatus) {
        if (!setup.serviceEnabled) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        if (state.enforcementEnabled && state.isTagPaired) {
            startActivity(SwitchOffActivity.intent(this))
            return
        }
        lifecycleScope.launch {
            store.setEnforcementEnabled(
                enabled = !state.enforcementEnabled,
                nowEpochMillis = System.currentTimeMillis(),
            )
        }
    }
}

/**
 * The network this phone is joined to, as the enforcement service would read it. Registering
 * again once [readable] flips is what lets the name through: Android redacts per registration.
 */
@Composable
private fun rememberJoinedSsid(readable: Boolean): String? {
    val context = LocalContext.current.applicationContext
    var joined by remember { mutableStateOf<String?>(null) }
    DisposableEffect(context, readable) {
        val monitor = HomeNetworkMonitor(context) { joined = it }
        runCatching { monitor.start() }
        onDispose { monitor.stop() }
    }
    return joined
}

/**
 * An instrument more than a menu: the dial is the screen, and everything under it is either the
 * Enforcement Switch or a setting you touch once a month.
 */
@Composable
fun MainScreen(
    state: AnalogyState,
    setup: SetupStatus,
    joinedSsid: String?,
    onAbout: () -> Unit,
    onSetup: () -> Unit,
    onAllowedApps: () -> Unit,
    onEnforcementSwitch: () -> Unit,
    onGrantSize: (Int) -> Unit,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val standing = standingOf(
        serviceEnabled = setup.serviceEnabled,
        enforcementEnabled = state.enforcementEnabled,
        homeSsids = state.homeSsids,
        networkReadable = setup.networkReadable,
        joinedSsid = joinedSsid,
        balanceSpent = state.ledger.isSpent,
    )
    // While the slider is held it is ahead of the store. The dial follows the thumb, and the
    // draft is dropped once the store has caught up, so neither snaps back on release.
    var grantSizeDraft by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(state.grantSizeMinutes) { grantSizeDraft = null }
    val grantSize = grantSizeDraft?.roundToInt() ?: state.grantSizeMinutes
    val ongoingSince = state.pausedAtEpochMillis.takeUnless { state.enforcementEnabled }

    ScreenFrame {
        LazyColumn(Modifier.fillMaxSize()) {
            item { Masthead(onAbout) }
            if (!setup.isComplete) {
                item { SetupCall(setup, onSetup) }
            }
            item {
                BalanceDial(
                    balanceMinutes = state.ledger.balanceMinutesCeil,
                    grantSizeMinutes = grantSize,
                    live = standing == Standing.ACTIVE || standing == Standing.SPENT,
                    modifier = Modifier.padding(horizontal = Space.gutter).padding(top = Space.xl),
                )
                StandingLine(standing, joinedSsid.orEmpty(), state.homeSsids)
            }
            item {
                EnforcementSwitch(
                    serviceEnabled = setup.serviceEnabled,
                    enabled = state.enforcementEnabled,
                    tagPaired = state.isTagPaired,
                    offSince = ongoingSince?.atZone(zone),
                    onClick = onEnforcementSwitch,
                )
            }
            item {
                GrantSize(
                    minutes = grantSize,
                    onDrag = { grantSizeDraft = it },
                    onRelease = { grantSizeDraft?.let { onGrantSize(it.roundToInt()) } },
                )
            }
            item {
                Hairline()
                NavRow(
                    title = "Allowed Apps",
                    supporting = when (val count = state.allowedApps.ticked.size) {
                        0 -> "Only dev.apoena apps, by default. Everything else is a Blocked App."
                        else -> "$count allowed, plus dev.apoena apps by default. " +
                            "Everything else is a Blocked App."
                    },
                    onClick = onAllowedApps,
                )
                Hairline()
                if (setup.isComplete) {
                    NavRow(
                        title = "Setup",
                        supporting = "Everything Analogy needs is in place.",
                        onClick = onSetup,
                    )
                    Hairline()
                }
            }
            item {
                Column(Modifier.padding(horizontal = Space.gutter).padding(top = Space.xxl)) {
                    SectionHeading("Tamper Log")
                    Text(
                        when {
                            state.tamperLog.isNotEmpty() || ongoingSince != null ->
                                "Every stretch of time Analogy was not enforcing."
                            // Before setup is finished there has been nothing to enforce, so
                            // an empty log is not yet a clean record.
                            !setup.isComplete -> "Nothing recorded yet."
                            else -> "Nothing recorded. Analogy has been enforcing the whole time."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xs, bottom = Space.sm),
                    )
                }
            }
            if (ongoingSince != null) {
                item {
                    TamperRow(span = "${tamperStart(ongoingSince.atZone(zone))} – now", length = "ongoing")
                }
            }
            items(state.tamperLog.reversed()) { TamperRow(it, zone) }
            item { Spacer(Modifier.height(Space.xxl)) }
        }
    }
}

private fun Long.atZone(zone: ZoneId): ZonedDateTime = Instant.ofEpochMilli(this).atZone(zone)

@Composable
private fun Masthead(onAbout: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.sm, top = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_leaf),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(Size.icon),
        )
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = Space.sm).weight(1f),
        )
        IconButton(onClick = onAbout) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = stringResource(R.string.about),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Until setup is finished nothing else on the screen is true yet, so this goes first. */
@Composable
private fun SetupCall(setup: SetupStatus, onSetup: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter).padding(top = Space.lg),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(Space.xl)) {
            SectionHeading("Not enforcing yet")
            Text(
                when (setup.outstanding) {
                    1 -> "One step left before Analogy can enforce anything."
                    else -> "${setup.outstanding} steps left before Analogy can enforce anything."
                },
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = Space.xs, bottom = Space.lg),
            )
            PrimaryButton("Finish setup", onClick = onSetup)
        }
    }
}

@Composable
private fun StandingLine(standing: Standing, joined: String, homes: Set<String>) {
    val scheme = MaterialTheme.colorScheme
    val (color, label, detail) = when (standing) {
        Standing.ACTIVE ->
            Triple(scheme.tertiary, "Restriction active", "You are joined to $joined.")
        Standing.SPENT ->
            Triple(scheme.primary, "Out of time", "Scan the Tag for more.")
        Standing.DORMANT ->
            Triple(
                scheme.onSurfaceVariant,
                "Dormant",
                "You are not joined to ${homeNetworkNames(homes)}. The Balance keeps until 4am.",
            )
        Standing.NETWORK_UNREADABLE ->
            Triple(scheme.error, "Not enforcing", "Android hides the Wi-Fi name from Analogy, so it cannot tell you are home.")
        Standing.NO_HOME_NETWORK ->
            Triple(scheme.onSurfaceVariant, "Dormant", "No Home Network is chosen yet.")
        Standing.SWITCHED_OFF ->
            Triple(scheme.error, "Not enforcing", "The Enforcement Switch is off.")
        Standing.SERVICE_OFF ->
            Triple(scheme.error, "Not enforcing", "The accessibility service is off.")
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.gutter)
            .padding(top = Space.lg, bottom = Space.xxl)
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            StatusDot(color)
            Text(label, style = MaterialTheme.typography.titleMedium, color = color)
        }
        Text(
            detail,
            style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading),
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Space.xs),
        )
    }
}

@Composable
private fun EnforcementSwitch(
    serviceEnabled: Boolean,
    enabled: Boolean,
    tagPaired: Boolean,
    offSince: ZonedDateTime?,
    onClick: () -> Unit,
) {
    val on = serviceEnabled && enabled
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            Modifier
                .then(
                    if (serviceEnabled) {
                        Modifier.toggleable(value = on, role = Role.Switch) { onClick() }
                    } else {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    }
                )
                .heightIn(min = Size.row)
                .padding(horizontal = Space.xl, vertical = Space.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Enforcement", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        !serviceEnabled -> "The accessibility service is off, so nothing is enforced."
                        on && tagPaired -> "On. Switching off takes a Tag\u00A0Scan."
                        on -> "On. Once a Tag is paired, switching off takes a Tag\u00A0Scan."
                        offSince != null -> "Off since ${tamperStart(offSince)}. It is going in the Tamper Log."
                        else -> "Off. It is going in the Tamper Log."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (serviceEnabled) {
                Switch(checked = on, onCheckedChange = null)
            } else {
                Text(
                    "Turn on",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GrantSize(minutes: Int, onDrag: (Float) -> Unit, onRelease: () -> Unit) {
    Column(
        Modifier.padding(horizontal = Space.gutter).padding(top = Space.xxl, bottom = Space.xl)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Grant Size",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                "$minutes min",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        val interactions = remember { MutableInteractionSource() }
        Slider(
            value = minutes.toFloat(),
            onValueChange = onDrag,
            onValueChangeFinished = onRelease,
            valueRange = GRANT_SIZE_FLOOR_MINUTES.toFloat()..GRANT_SIZE_CEILING_MINUTES.toFloat(),
            steps = (GRANT_SIZE_CEILING_MINUTES - GRANT_SIZE_FLOOR_MINUTES) / GRANT_SIZE_STEP_MINUTES - 1,
            interactionSource = interactions,
            // The stock track is a slab of accent wider than anything on the dial. A hairline
            // with a round thumb keeps the dial the loudest thing on the screen.
            thumb = { SliderDefaults.Thumb(interactions, thumbSize = DpSize(SliderThumb, SliderThumb)) },
            track = {
                SliderDefaults.Track(
                    sliderState = it,
                    modifier = Modifier.height(SliderTrack),
                    drawStopIndicator = null,
                    drawTick = { _, _ -> },
                    thumbTrackGapSize = 0.dp,
                    trackInsideCornerSize = 0.dp,
                )
            },
            modifier = Modifier.semantics { contentDescription = "Grant Size, $minutes minutes" },
        )
        Text(
            "A Grant sets the Balance to this, never more. A change applies from the next Grant.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val GRANT_SIZE_STEP_MINUTES = 5
private val SliderThumb = 20.dp
private val SliderTrack = 4.dp

@Composable
private fun TamperRow(entry: TamperEntry, zone: ZoneId) = TamperRow(
    span = tamperSpan(entry.fromEpochMillis.atZone(zone), entry.toEpochMillis.atZone(zone)),
    length = durationLabel(entry.durationMillis),
)

@Composable
private fun TamperRow(span: String, length: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.gutter, vertical = Space.sm)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Space.lg),
    ) {
        Text(span, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            length,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

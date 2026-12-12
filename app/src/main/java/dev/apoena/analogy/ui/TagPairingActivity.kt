package dev.apoena.analogy.ui

import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.apoena.analogy.data.AnalogyStore
import dev.apoena.analogy.nfc.AnalogyTag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

sealed interface Pairing {
    /** Listening for a tag. */
    data object Waiting : Pairing

    /** Still listening, after a tag that could not be written. */
    data class Failed(val reason: String) : Pairing

    data object NfcOff : Pairing
    data object NoNfc : Pairing
    data object Paired : Pairing
}

/** Pairing writes a fresh secret to the Tag and remembers it alongside the tag's factory UID. */
class TagPairingActivity : ComponentActivity() {

    private val pairing = MutableStateFlow<Pairing>(Pairing.Waiting)
    private val adapter by lazy { NfcAdapter.getDefaultAdapter(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        analogyEdgeToEdge()
        setContent {
            AnalogyTheme {
                val state by pairing.collectAsStateWithLifecycle()
                TagPairingScreen(
                    pairing = state,
                    onOpenNfcSettings = { startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) },
                    onDone = ::finish,
                    onBack = ::finish,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val nfc = adapter
        // Read again on every resume: the only way out of "NFC is off" is a trip to Settings.
        pairing.value = when {
            nfc == null -> Pairing.NoNfc
            !nfc.isEnabled -> Pairing.NfcOff
            pairing.value == Pairing.NfcOff -> Pairing.Waiting
            else -> pairing.value
        }
        nfc?.enableReaderMode(
            this,
            ::onTagDiscovered,
            // No SKIP_NDEF_CHECK: without the NDEF scan, Ndef.get() returns null and even a
            // perfectly good NTAG215 looks like it cannot hold a message.
            NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V,
            null,
        )
    }

    override fun onPause() {
        super.onPause()
        adapter?.disableReaderMode(this)
    }

    private fun onTagDiscovered(tag: Tag) {
        val secret = AnalogyTag.newSecret()
        AnalogyTag.writeSecret(tag, secret)
            .onFailure { pairing.value = Pairing.Failed(it.message ?: "Could not write to that tag.") }
            .onSuccess {
                lifecycleScope.launch {
                    AnalogyStore(this@TagPairingActivity).pairTag(AnalogyTag.uidOf(tag), secret)
                    pairing.value = Pairing.Paired
                }
            }
    }
}

@Composable
fun TagPairingScreen(
    pairing: Pairing,
    onOpenNfcSettings: () -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit,
) {
    val (title, message) = when (pairing) {
        Pairing.Waiting -> "Pair your Tag" to "Hold the back of your phone against the tag."
        is Pairing.Failed -> "Pair your Tag" to "${pairing.reason} Hold the tag steady and try again."
        Pairing.NfcOff -> "NFC is off" to "Analogy needs NFC to write to the tag."
        Pairing.NoNfc -> "No NFC here" to "This phone cannot read a tag, so it cannot pair one."
        Pairing.Paired -> "Tag paired" to "Put it somewhere you have to walk to."
    }
    ScreenFrame {
        Column(Modifier.fillMaxSize()) {
            BackBar(onBack)
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = Space.xxl),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PairingEmblem(pairing)
                Text(
                    title,
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Space.xl).semantics { heading() },
                )
                Text(
                    message,
                    style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading),
                    color = if (pairing is Pairing.Failed) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = Space.sm)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                val button = Modifier.padding(top = Space.xxl)
                when (pairing) {
                    Pairing.Paired -> PrimaryButton("Done", onDone, button)
                    Pairing.NfcOff -> QuietButton("Open NFC settings", onOpenNfcSettings, button)
                    else -> Unit
                }
            }
        }
    }
}

private val EmblemSize = 200.dp
private val EmblemCore = 80.dp
private val EmblemIcon = 36.dp
private val RingStroke = 1.5.dp
private const val RINGS = 3
private const val RING_ALPHA = 0.7f
private const val RIPPLE_MILLIS = 2400

/**
 * Rings travel outward while the phone is listening for a tag and stand still when it is not, so
 * the motion means "hold it here now" rather than decorating the wait.
 */
@Composable
private fun PairingEmblem(pairing: Pairing) {
    val scheme = MaterialTheme.colorScheme
    val listening = pairing == Pairing.Waiting || pairing is Pairing.Failed
    val phase = if (listening && !rememberReducedMotion()) {
        val ripple = rememberInfiniteTransition(label = "listening")
        ripple.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(RIPPLE_MILLIS, easing = LinearEasing), RepeatMode.Restart),
            label = "ripple",
        ).value
    } else {
        0f
    }
    val ringColor = when {
        pairing == Pairing.Paired -> scheme.tertiary
        listening -> scheme.primary
        else -> scheme.outline
    }
    Box(Modifier.size(EmblemSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val inner = EmblemCore.toPx() / 2
            val outer = size.minDimension / 2 - RingStroke.toPx()
            repeat(RINGS) { ring ->
                val travelled = (phase + ring.toFloat() / RINGS) % 1f
                drawCircle(
                    color = ringColor,
                    radius = inner + (outer - inner) * travelled,
                    alpha = (1f - travelled) * RING_ALPHA,
                    style = Stroke(RingStroke.toPx()),
                )
            }
        }
        Box(
            Modifier
                .size(EmblemCore)
                .background(
                    if (pairing == Pairing.Paired) scheme.tertiary else scheme.surfaceContainerHigh,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (pairing == Pairing.Paired) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = scheme.onTertiary,
                    modifier = Modifier.size(EmblemIcon),
                )
            } else {
                Icon(
                    Icons.Rounded.Nfc,
                    contentDescription = null,
                    tint = if (listening) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(EmblemIcon),
                )
            }
        }
    }
}

/** True when the system has animations switched off, which is Android's reduced-motion setting. */
@Composable
private fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

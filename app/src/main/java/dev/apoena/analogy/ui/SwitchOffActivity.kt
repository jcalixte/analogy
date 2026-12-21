package dev.apoena.analogy.ui

import android.content.Context
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.apoena.analogy.data.AnalogyStore
import dev.apoena.analogy.nfc.AnalogyTag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

sealed interface SwitchOff {
    /** Listening for the paired Tag. */
    data object Waiting : SwitchOff

    /** Still listening, after a tag that was not the paired one. */
    data object NotYourTag : SwitchOff

    data object NfcOff : SwitchOff
    data object NoNfc : SwitchOff
    data object SwitchedOff : SwitchOff
}

/**
 * Switching the Enforcement Switch off costs the same walk as a Tag Grant. Reader mode holds the
 * NFC radio while this screen is up, so the scan that switches off never also grants time.
 */
class SwitchOffActivity : ComponentActivity() {

    private val switchOff = MutableStateFlow<SwitchOff>(SwitchOff.Waiting)
    private val adapter by lazy { NfcAdapter.getDefaultAdapter(this) }
    private val store by lazy { AnalogyStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        analogyEdgeToEdge()
        setContent {
            AnalogyTheme {
                val state by switchOff.collectAsStateWithLifecycle()
                SwitchOffScreen(
                    switchOff = state,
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
        if (switchOff.value == SwitchOff.SwitchedOff) return
        switchOff.value = when {
            nfc == null -> SwitchOff.NoNfc
            !nfc.isEnabled -> SwitchOff.NfcOff
            switchOff.value == SwitchOff.NfcOff -> SwitchOff.Waiting
            else -> switchOff.value
        }
        nfc?.enableReaderMode(
            this,
            ::onTagDiscovered,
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
        lifecycleScope.launch {
            if (switchOff.value == SwitchOff.SwitchedOff) return@launch
            val state = store.stateNow()
            val paired = AnalogyTag.isPaired(
                uid = AnalogyTag.uidOf(tag),
                secrets = listOf(AnalogyTag.cachedSecretOn(tag)),
                pairedUid = state.tagUid,
                pairedSecret = state.tagSecret,
            )
            if (!paired) {
                switchOff.value = SwitchOff.NotYourTag
                return@launch
            }
            // Already off means a Tamper Log entry is open; switching off again would move its
            // start forward and shorten the record.
            if (state.enforcementEnabled) {
                store.setEnforcementEnabled(enabled = false, nowEpochMillis = System.currentTimeMillis())
            }
            switchOff.value = SwitchOff.SwitchedOff
        }
    }

    companion object {
        fun intent(context: Context) = Intent(context, SwitchOffActivity::class.java)
    }
}

@Composable
fun SwitchOffScreen(
    switchOff: SwitchOff,
    onOpenNfcSettings: () -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit,
) {
    val (title, message) = when (switchOff) {
        SwitchOff.Waiting ->
            "Walk to your Tag" to "Switching enforcement off costs a Tag\u00A0Scan, the same walk as more time. " +
                "Hold the back of your phone against the tag."
        SwitchOff.NotYourTag ->
            "Walk to your Tag" to "That is not your Tag. Hold the paired one steady and try again."
        SwitchOff.NfcOff ->
            "NFC is off" to "Switching enforcement off takes a Tag\u00A0Scan, and Analogy needs NFC to read it."
        SwitchOff.NoNfc ->
            "No NFC here" to "This phone cannot read the Tag, so it cannot switch enforcement off."
        SwitchOff.SwitchedOff ->
            "Enforcement is off" to "It is going in the Tamper Log. Switching back on is one tap."
    }
    ScreenFrame {
        Column(Modifier.fillMaxSize()) {
            BackBar(onBack)
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = Space.xxl),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TagEmblem(
                    listening = switchOff == SwitchOff.Waiting || switchOff == SwitchOff.NotYourTag,
                    done = switchOff == SwitchOff.SwitchedOff,
                    doneColor = MaterialTheme.colorScheme.error,
                    onDoneColor = MaterialTheme.colorScheme.onError,
                    doneIcon = Icons.Rounded.LockOpen,
                )
                Text(
                    title,
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Space.xl).semantics { heading() },
                )
                Text(
                    message,
                    style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading),
                    color = if (switchOff == SwitchOff.NotYourTag) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = Space.sm)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                val button = Modifier.padding(top = Space.xxl)
                when (switchOff) {
                    SwitchOff.SwitchedOff -> PrimaryButton("Done", onDone, button)
                    SwitchOff.NfcOff -> QuietButton("Open NFC settings", onOpenNfcSettings, button)
                    // Nothing is lost by walking away: leaving here keeps enforcement on.
                    else -> QuietButton("Keep it on", onBack, button)
                }
            }
        }
    }
}

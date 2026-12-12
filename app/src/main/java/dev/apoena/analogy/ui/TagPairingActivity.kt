package dev.apoena.analogy.ui

import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.apoena.analogy.data.AnalogyStore
import dev.apoena.analogy.nfc.AnalogyTag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Pairing writes a fresh secret to the Tag and remembers it alongside the tag's factory UID. */
class TagPairingActivity : ComponentActivity() {

    private val status = MutableStateFlow("Hold your phone against the tag.")
    private val paired = MutableStateFlow(false)
    private val adapter by lazy { NfcAdapter.getDefaultAdapter(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (adapter == null) status.value = "This phone has no NFC."
        setContent {
            AnalogyTheme {
                val message by status.collectAsStateWithLifecycle()
                val done by paired.collectAsStateWithLifecycle()
                Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (done) "Tag paired" else "Pair your tag",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        if (done) {
                            Button(onClick = ::finish, modifier = Modifier.padding(top = 32.dp)) {
                                Text("Done")
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        adapter?.enableReaderMode(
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
            .onFailure { status.value = it.message ?: "Could not write to that tag." }
            .onSuccess {
                lifecycleScope.launch {
                    AnalogyStore(this@TagPairingActivity).pairTag(AnalogyTag.uidOf(tag), secret)
                    status.value = "Put it somewhere you have to walk to."
                    paired.value = true
                }
            }
    }
}

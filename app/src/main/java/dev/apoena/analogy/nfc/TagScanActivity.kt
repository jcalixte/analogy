package dev.apoena.analogy.nfc

import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import dev.apoena.analogy.data.AnalogyStore
import dev.apoena.analogy.enforcement.AnalogyAccessibilityService
import kotlinx.coroutines.launch

/**
 * Launched by the system when the paired Tag is tapped, from wherever you happen to be.
 * Verifies UID and secret, issues a Tag Grant, and gets out of the way.
 */
class TagScanActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        val store = AnalogyStore(this)
        lifecycleScope.launch {
            val state = store.stateNow()
            val message = when {
                !state.isTagPaired -> "No tag is paired yet. Pair one in Analogy first."
                !matches(intent, state.tagUid, state.tagSecret) -> "That is not your tag."
                else -> {
                    store.saveLedger(state.ledger.granted(state.grantSizeMinutes))
                    AnalogyAccessibilityService.broadcastGrant(this@TagScanActivity)
                    "${state.grantSizeMinutes} minutes."
                }
            }
            Toast.makeText(this@TagScanActivity, message, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun matches(intent: Intent, uid: String?, secret: String?): Boolean {
        val tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java) ?: return false
        if (AnalogyTag.uidOf(tag) != uid) return false
        val messages = intent.getParcelableArrayExtra(
            NfcAdapter.EXTRA_NDEF_MESSAGES,
            NdefMessage::class.java,
        ).orEmpty()
        return messages.any { AnalogyTag.secretIn(it) == secret }
    }
}

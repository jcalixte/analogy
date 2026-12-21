package dev.apoena.analogy.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import java.security.SecureRandom

/**
 * A Tag is identified by its factory UID *and* a secret written at pairing. The UID is locked at
 * manufacture on an NTAG215, so copying the payload onto a spare tag produces one the app rejects.
 */
object AnalogyTag {

    /** A private MIME type means tapping the paired tag launches Analogy from anywhere. */
    const val MIME_TYPE = "application/vnd.com.jclab.analogy"

    private const val SECRET_BYTES = 16

    fun uidOf(tag: Tag): String = tag.id.toHex()

    fun newSecret(): String = ByteArray(SECRET_BYTES)
        .also { SecureRandom().nextBytes(it) }
        .toHex()

    fun writeSecret(tag: Tag, secret: String): Result<Unit> = runCatching {
        val message = NdefMessage(NdefRecord.createMime(MIME_TYPE, secret.toByteArray()))
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.use {
                it.connect()
                require(it.isWritable) { "This tag is read-only." }
                require(it.maxSize >= message.byteArrayLength) { "This tag is too small." }
                it.writeNdefMessage(message)
            }
        } else {
            val formatable = NdefFormatable.get(tag)
                ?: error("Unsupported tag (${tag.techList.joinToString().substringAfterLast('.')}).")
            formatable.use {
                it.connect()
                it.format(message)
            }
        }
    }

    /** The paired Tag, and nothing else: the factory UID *and* the written secret must match. */
    fun isPaired(uid: String, secrets: List<String?>, pairedUid: String?, pairedSecret: String?): Boolean =
        pairedUid != null && pairedSecret != null && uid == pairedUid && pairedSecret in secrets

    /** What reader mode already read off the tag, so checking it needs no second round trip. */
    fun cachedSecretOn(tag: Tag): String? =
        runCatching { Ndef.get(tag)?.cachedNdefMessage }.getOrNull()?.let(::secretIn)

    fun secretIn(message: NdefMessage): String? = message.records
        .firstOrNull { it.toMimeType() == MIME_TYPE }
        ?.payload
        ?.decodeToString()

    private fun ByteArray.toHex(): String = joinToString("") { "%02X".format(it) }
}

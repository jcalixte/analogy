package dev.apoena.analogy

import dev.apoena.analogy.nfc.AnalogyTag
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PairedTagTest {

    @Test
    fun `the paired tag matches on UID and secret`() {
        assertTrue(AnalogyTag.isPaired("04A1", listOf("s3cret"), "04A1", "s3cret"))
    }

    @Test
    fun `a copy of the secret on a spare tag is rejected`() {
        assertFalse(AnalogyTag.isPaired("04B2", listOf("s3cret"), "04A1", "s3cret"))
    }

    @Test
    fun `the paired tag with its secret overwritten is rejected`() {
        assertFalse(AnalogyTag.isPaired("04A1", listOf("other", null), "04A1", "s3cret"))
    }

    @Test
    fun `nothing matches before a tag is paired`() {
        assertFalse(AnalogyTag.isPaired("04A1", listOf("s3cret"), null, null))
    }
}

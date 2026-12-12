package dev.apoena.analogy

import dev.apoena.analogy.domain.AllowedApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllowedAppsTest {

    @Test
    fun `an app is a Blocked App until ticked`() {
        assertFalse("com.example.feed" in AllowedApps())
        assertTrue("com.example.feed" in AllowedApps().with("com.example.feed", allowed = true))
    }

    @Test
    fun `a dev apoena app is an Allowed App without being ticked`() {
        assertTrue("dev.apoena.macroplan" in AllowedApps())
    }

    @Test
    fun `the default is a package prefix, not a name that merely starts the same`() {
        assertFalse("dev.apoenafake.feed" in AllowedApps())
        assertFalse("com.dev.apoena.feed" in AllowedApps())
    }

    @Test
    fun `unticking a default makes it a Blocked App, and ticking it restores the default`() {
        val unticked = AllowedApps().with("dev.apoena.macroplan", allowed = false)
        assertFalse("dev.apoena.macroplan" in unticked)
        assertEquals(AllowedApps(), unticked.with("dev.apoena.macroplan", allowed = true))
    }

    @Test
    fun `unticking a default that was ticked before the default existed still blocks it`() {
        val before = AllowedApps(ticked = setOf("dev.apoena.macroplan"))
        assertFalse("dev.apoena.macroplan" in before.with("dev.apoena.macroplan", allowed = false))
    }

    @Test
    fun `unticking an ordinary app leaves nothing behind`() {
        val ticked = AllowedApps().with("com.example.feed", allowed = true)
        assertEquals(AllowedApps(), ticked.with("com.example.feed", allowed = false))
    }
}

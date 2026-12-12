package dev.apoena.analogy

import dev.apoena.analogy.domain.Conditions
import dev.apoena.analogy.domain.Ledger
import dev.apoena.analogy.domain.dayOf
import dev.apoena.analogy.domain.decodeTamperLog
import dev.apoena.analogy.domain.encodeTamperLog
import dev.apoena.analogy.domain.enforce
import dev.apoena.analogy.domain.isHomeEcho
import dev.apoena.analogy.domain.needsDayGrant
import dev.apoena.analogy.domain.TamperEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

private val PARIS: ZoneId = ZoneId.of("Europe/Paris")

private fun at(text: String) = LocalDateTime.parse(text).atZone(PARIS).toInstant()

class DayTest {

    @Test
    fun `late night still belongs to the previous Day`() {
        assertEquals(LocalDate.parse("2026-08-22"), dayOf(at("2026-08-23T03:59:00"), PARIS))
    }

    @Test
    fun `the Day rolls at four in the morning`() {
        assertEquals(LocalDate.parse("2026-08-23"), dayOf(at("2026-08-23T04:00:00"), PARIS))
    }
}

class LedgerTest {

    private val today = LocalDate.parse("2026-08-22")

    @Test
    fun `a Grant sets the Balance rather than adding to it`() {
        val ledger = Ledger(balanceMillis = TimeUnit.MINUTES.toMillis(25), day = today)
        assertEquals(TimeUnit.MINUTES.toMillis(30), ledger.granted(30).balanceMillis)
    }

    @Test
    fun `four Tag Scans in a row are worth one`() {
        val ledger = Ledger(day = today).granted(30).granted(30).granted(30).granted(30)
        assertEquals(TimeUnit.MINUTES.toMillis(30), ledger.balanceMillis)
    }

    @Test
    fun `a Grant above the ceiling is clamped`() {
        assertEquals(TimeUnit.MINUTES.toMillis(60), Ledger(day = today).granted(240).balanceMillis)
    }

    @Test
    fun `rolling to a new Day wipes the Balance and re-arms the Day Grant`() {
        val spent = Ledger(day = today).dayGranted(30).consumed(TimeUnit.MINUTES.toMillis(10))
        val rolled = spent.rolledTo(today.plusDays(1))
        assertEquals(0L, rolled.balanceMillis)
        assertFalse(rolled.dayGrantIssued)
    }

    @Test
    fun `rolling within the same Day changes nothing`() {
        val ledger = Ledger(day = today).dayGranted(30)
        assertEquals(ledger, ledger.rolledTo(today))
    }

    @Test
    fun `the Balance never goes below zero`() {
        val ledger = Ledger(day = today).granted(30).consumed(TimeUnit.HOURS.toMillis(5))
        assertEquals(0L, ledger.balanceMillis)
        assertTrue(ledger.isSpent)
    }
}

class RestrictionTest {

    private val ledger = Ledger(balanceMillis = TimeUnit.MINUTES.toMillis(10))
    private val spent = Ledger(balanceMillis = 0L)

    @Test
    fun `off the Home Network nothing is restricted`() {
        val result = enforce(Conditions(false, screenOn = true, foregroundIsBlockedApp = true), spent)
        assertFalse(result.restrictionActive)
        assertFalse(result.showBlockScreen)
        assertFalse(result.consuming)
    }

    @Test
    fun `an Allowed App never consumes Balance`() {
        val result = enforce(Conditions(true, screenOn = true, foregroundIsBlockedApp = false), ledger)
        assertFalse(result.consuming)
        assertFalse(result.showBlockScreen)
    }

    @Test
    fun `a Blocked App with the screen off does not consume Balance`() {
        val result = enforce(Conditions(true, screenOn = false, foregroundIsBlockedApp = true), ledger)
        assertFalse(result.consuming)
    }

    @Test
    fun `a Blocked App behind the lock screen does not consume Balance`() {
        val result = enforce(
            Conditions(true, screenOn = true, foregroundIsBlockedApp = true, deviceUnlocked = false),
            ledger,
        )
        assertFalse(result.consuming)
    }

    @Test
    fun `the Block Screen waits behind the lock screen rather than being torn down`() {
        val result = enforce(
            Conditions(true, screenOn = true, foregroundIsBlockedApp = true, deviceUnlocked = false),
            spent,
        )
        assertTrue(result.showBlockScreen)
    }

    @Test
    fun `a Blocked App on screen at home consumes Balance`() {
        val result = enforce(Conditions(true, screenOn = true, foregroundIsBlockedApp = true), ledger)
        assertTrue(result.consuming)
        assertFalse(result.showBlockScreen)
    }

    @Test
    fun `a spent Balance blocks the app`() {
        val result = enforce(Conditions(true, screenOn = true, foregroundIsBlockedApp = true), spent)
        assertTrue(result.showBlockScreen)
        assertFalse(result.consuming)
    }

    @Test
    fun `the Block Screen stays up with the screen off so it is there on wake`() {
        val result = enforce(Conditions(true, screenOn = false, foregroundIsBlockedApp = true), spent)
        assertTrue(result.showBlockScreen)
    }

    @Test
    fun `the master switch off means nothing is restricted, even at home`() {
        val result = enforce(
            Conditions(true, screenOn = true, foregroundIsBlockedApp = true, enforcementEnabled = false),
            spent,
        )
        assertFalse(result.restrictionActive)
        assertFalse(result.showBlockScreen)
        assertFalse(result.consuming)
    }

    @Test
    fun `the master switch off suppresses the Day Grant too`() {
        val conditions =
            Conditions(true, screenOn = true, foregroundIsBlockedApp = false, enforcementEnabled = false)
        assertFalse(needsDayGrant(enforce(conditions, spent), spent))
    }

    @Test
    fun `the Day Grant fires from Restriction being active, not from joining`() {
        val active = enforce(Conditions(true, screenOn = false, foregroundIsBlockedApp = false), spent)
        assertTrue(needsDayGrant(active, spent))
    }

    @Test
    fun `the Day Grant fires only once per Day`() {
        val granted = Ledger().dayGranted(30)
        val active = enforce(Conditions(true, screenOn = true, foregroundIsBlockedApp = true), granted)
        assertFalse(needsDayGrant(active, granted))
    }
}

class TamperLogTest {

    @Test
    fun `entries survive a round trip`() {
        val entries = listOf(TamperEntry(1_000L, 2_000L), TamperEntry(3_000L, 9_000L))
        assertEquals(entries, decodeTamperLog(encodeTamperLog(entries)))
    }

    @Test
    fun `a corrupt line is dropped rather than crashing`() {
        assertEquals(
            listOf(TamperEntry(1L, 2L)),
            decodeTamperLog("1|2\nnonsense\n\n4|"),
        )
    }
}

class ForegroundTest {

    @Test
    fun `the app just left cannot claim the foreground back on its way out`() {
        assertTrue(isHomeEcho("com.zhiliaoapp.musically", "com.zhiliaoapp.musically", 120))
    }

    @Test
    fun `reopening the same app later is a return, not an echo`() {
        assertFalse(isHomeEcho("com.zhiliaoapp.musically", "com.zhiliaoapp.musically", 5_000))
    }

    @Test
    fun `another app coming up is never an echo`() {
        assertFalse(isHomeEcho("com.whatsapp", "com.zhiliaoapp.musically", 120))
    }

    @Test
    fun `nothing is an echo when Go home was never tapped`() {
        assertFalse(isHomeEcho("com.zhiliaoapp.musically", null, 120))
    }
}

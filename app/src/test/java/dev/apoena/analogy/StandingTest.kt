package dev.apoena.analogy

import dev.apoena.analogy.ui.Standing
import dev.apoena.analogy.ui.standingOf
import org.junit.Assert.assertEquals
import org.junit.Test

class StandingTest {

    private fun standing(
        serviceEnabled: Boolean = true,
        enforcementEnabled: Boolean = true,
        homeSsid: String? = "Attic",
        joinedSsid: String? = "Attic",
        balanceSpent: Boolean = false,
    ) = standingOf(serviceEnabled, enforcementEnabled, homeSsid, joinedSsid, balanceSpent)

    @Test
    fun `joined to the Home Network with Balance left, Restriction is active`() {
        assertEquals(Standing.ACTIVE, standing())
    }

    @Test
    fun `joined to the Home Network with no Balance, it is spent`() {
        assertEquals(Standing.SPENT, standing(balanceSpent = true))
    }

    @Test
    fun `on another network or on none, Restriction is dormant`() {
        assertEquals(Standing.DORMANT, standing(joinedSsid = "Cafe"))
        assertEquals(Standing.DORMANT, standing(joinedSsid = null))
    }

    @Test
    fun `a name differing only in case is not the Home Network`() {
        assertEquals(Standing.DORMANT, standing(joinedSsid = "attic"))
    }

    @Test
    fun `with no Home Network chosen, an unreadable network is not mistaken for it`() {
        assertEquals(Standing.NO_HOME_NETWORK, standing(homeSsid = null, joinedSsid = null))
        assertEquals(Standing.NO_HOME_NETWORK, standing(homeSsid = " ", joinedSsid = " "))
    }

    @Test
    fun `the Enforcement Switch off outranks being at home`() {
        assertEquals(Standing.SWITCHED_OFF, standing(enforcementEnabled = false))
    }

    @Test
    fun `the service off outranks everything`() {
        assertEquals(
            Standing.SERVICE_OFF,
            standing(serviceEnabled = false, enforcementEnabled = false, balanceSpent = true),
        )
    }
}

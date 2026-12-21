package dev.apoena.analogy

import dev.apoena.analogy.ui.NetworkChoice
import dev.apoena.analogy.ui.NetworkChoice.Note
import dev.apoena.analogy.ui.homeNetworkNames
import dev.apoena.analogy.ui.networkChoices
import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkChoicesTest {

    private val nearby = listOf("Attic", "Livebox-4F2A", "maison")

    @Test
    fun `the joined network leads, then the Home Network, then the rest`() {
        assertEquals(
            listOf(
                NetworkChoice("maison", Note.CONNECTED),
                NetworkChoice("Cabin", Note.HOME),
                NetworkChoice("Attic"),
                NetworkChoice("Livebox-4F2A"),
            ),
            networkChoices(connected = "maison", homes = listOf("Cabin"), nearby = nearby, query = ""),
        )
    }

    @Test
    fun `a Home Network you are joined to is listed once`() {
        assertEquals(
            listOf(
                NetworkChoice("maison", Note.CONNECTED),
                NetworkChoice("Attic"),
                NetworkChoice("Livebox-4F2A"),
            ),
            networkChoices(connected = "maison", homes = listOf("maison"), nearby = nearby, query = ""),
        )
    }

    @Test
    fun `every Home Network is listed after the joined network`() {
        assertEquals(
            listOf(
                NetworkChoice("Gite-du-Lac", Note.CONNECTED),
                NetworkChoice("maison", Note.HOME),
                NetworkChoice("Attic"),
                NetworkChoice("Livebox-4F2A"),
            ),
            networkChoices(
                connected = "Gite-du-Lac",
                homes = listOf("maison", "Gite-du-Lac"),
                nearby = nearby,
                query = "",
            ),
        )
    }

    @Test
    fun `the filter matches anywhere in the name, whatever the case`() {
        assertEquals(
            listOf(NetworkChoice("Livebox-4F2A"), NetworkChoice("box", Note.TYPED)),
            networkChoices(connected = null, homes = emptyList(), nearby = nearby, query = "box"),
        )
    }

    @Test
    fun `a name that is listed exactly is not offered a second time as typed`() {
        assertEquals(
            listOf(NetworkChoice("Attic")),
            networkChoices(connected = null, homes = emptyList(), nearby = nearby, query = " Attic "),
        )
    }

    @Test
    fun `a name differing only in case is still a different network`() {
        assertEquals(
            listOf(NetworkChoice("Attic"), NetworkChoice("attic", Note.TYPED)),
            networkChoices(connected = null, homes = emptyList(), nearby = nearby, query = "attic"),
        )
    }

    @Test
    fun `with nothing listed, a typed name is still a choice`() {
        assertEquals(
            listOf(NetworkChoice("Hidden", Note.TYPED)),
            networkChoices(connected = null, homes = emptyList(), nearby = emptyList(), query = "Hidden"),
        )
    }

    @Test
    fun `with nothing listed and nothing typed, there is nothing to choose`() {
        assertEquals(
            emptyList<NetworkChoice>(),
            networkChoices(connected = null, homes = emptyList(), nearby = emptyList(), query = "  "),
        )
    }

    @Test
    fun `Home Network names read as a sentence`() {
        assertEquals("Attic", homeNetworkNames(setOf("Attic")))
        assertEquals("Attic or Cabin", homeNetworkNames(setOf("Cabin", "Attic")))
        assertEquals("Attic, Cabin and Gite", homeNetworkNames(setOf("Gite", "Attic", "Cabin"), "and"))
    }
}

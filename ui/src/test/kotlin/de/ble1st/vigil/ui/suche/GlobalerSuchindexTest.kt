package de.ble1st.vigil.ui.suche

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalerSuchindexTest {
    private fun eintrag(
        kategorie: GlobaleKategorie,
        id: String,
        titel: String,
        beschreibung: String = "",
        stichwoerter: List<String> = emptyList(),
    ) = GlobalerEintrag(kategorie, id, titel, beschreibung, stichwoerter)

    private val index = GlobalerSuchindex(
        listOf(
            eintrag(GlobaleKategorie.SEITEN, "EINSTELLUNGEN", "Einstellungen"),
            eintrag(GlobaleKategorie.RICHTLINIEN, "bluetooth", "Bluetooth sperren"),
            eintrag(GlobaleKategorie.APPS, "de.example.bluetooth", "Bluetooth Tester"),
            eintrag(GlobaleKategorie.WAECHTER, "BLUETOOTH_KOPPLUNG", "Bluetooth-Kopplung"),
            eintrag(GlobaleKategorie.PROTOKOLL, "7", "#7 Bluetooth verbunden"),
            eintrag(GlobaleKategorie.SEITEN, "INFO", "Info", "Bluetooth wird nur hier erwähnt"),
        ),
    )

    @Test
    fun `leere und zu kurze Anfragen liefern keine Treffer`() {
        assertTrue(index.suche("").isEmpty())
        assertTrue(index.suche("b").isEmpty())
    }

    @Test
    fun `exakte Kennung steht vor anderen Kategorien`() {
        val treffer = index.suche("bluetooth")
        assertEquals(GlobaleKategorie.RICHTLINIEN, treffer.first().eintrag.kategorie)
        assertEquals("bluetooth", treffer.first().eintrag.id)
        assertEquals(5, treffer.size)
    }

    @Test
    fun `Kategoriefilter und UND-Suche gelten gemeinsam`() {
        val apps = index.suche("bluetooth", setOf(GlobaleKategorie.APPS))
        assertEquals(listOf("de.example.bluetooth"), apps.map { it.eintrag.id })
        assertTrue(index.suche("bluetooth einstellungen").isEmpty())
        assertEquals(index.suche("bluetooth"), index.suche("sperren bluetooth"))
    }

    @Test
    fun `Fuzzy und Beschreibung werden gefunden`() {
        assertTrue(index.suche("bluetoth").isNotEmpty())
        assertEquals(listOf("INFO"), index.suche("erwähnt").map { it.eintrag.id })
    }

    @Test
    fun `Limit gilt je Kategorie und Reihenfolge ist deterministisch`() {
        val viele = GlobalerSuchindex(
            (1..25).map { nummer ->
                eintrag(GlobaleKategorie.APPS, "app$nummer", "App $nummer", stichwoerter = listOf("test"))
            },
        )
        val treffer = viele.suche("test", limitJeKategorie = 3)
        assertEquals(3, treffer.size)
        assertEquals(treffer, viele.suche("test", limitJeKategorie = 3))
    }
}

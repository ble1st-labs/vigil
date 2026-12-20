package de.ble1st.vigil.kern.waechter

import de.ble1st.vigil.kern.auswertung.Appverkehr
import de.ble1st.vigil.kern.auswertung.Netzbefund
import de.ble1st.vigil.kern.auswertung.Netzerkennung
import de.ble1st.vigil.kern.auswertung.Netzmeldemarke
import de.ble1st.vigil.kern.auswertung.Netzverkehrstand
import de.ble1st.vigil.kern.ereignis.Meldestufe
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VertrauensruecknahmeTest {
    @Test
    fun `WLAN-Vertrauen und offene Sitzung werden zurueckgenommen`() {
        val sitzung = Wlansitzung(
            id = "1",
            sicherheit = Wlansicherheit.OFFEN,
            beginnWandMs = 10L,
            schluessel = "abc123",
            stufe = Meldestufe.WARNUNG,
            grund = Wlanohnemeldung.VERTRAUT,
        )
        val schluessel = checkNotNull(sitzung.vertrauensschluessel)
        val offen = WlanWaechter.OFFEN + sitzung.id
        val vertrauen = WlanWaechter.VERTRAUT + schluessel
        val g = Grundlinie(
            bekannt = setOf(offen, vertrauen),
            gemeldet = setOf(offen),
            namen = mapOf(
                offen to sitzung.text,
                vertrauen to Wlanvertrauen(Wlansicherheit.OFFEN, 20L).text,
            ),
        )
        val neu = checkNotNull(Vertrauensruecknahme.wlan(g, schluessel))
        assertTrue(vertrauen !in neu.namen)
        assertTrue(offen !in neu.gemeldet)
        val geaendert = checkNotNull(neu.namen[offen]).let(Wlansitzung::lesen)
        assertNull(geaendert?.grund)
        assertNull(geaendert?.stufe)
    }

    @Test
    fun `Display-Vertrauen wird auch fuer offene Sitzung geloescht`() {
        val sitzung = Zielsitzung(
            schluessel = "display1",
            art = Displayart.EXTERN,
            name = "Monitor",
            beginnWandMs = 10L,
            stufe = Meldestufe.WARNUNG,
            grund = Ohnemeldung.VERTRAUT,
        )
        val offen = UebertragungWaechter.OFFEN + sitzung.schluessel
        val vertrauen = UebertragungWaechter.VERTRAUT + sitzung.schluessel
        val g = Grundlinie(
            bekannt = setOf(offen, vertrauen),
            gemeldet = setOf(offen),
            namen = mapOf(
                offen to sitzung.text,
                vertrauen to Vertrauensmerkmal(Displayart.EXTERN, "Monitor", null, null, 20L).text,
            ),
        )
        val neu = checkNotNull(Vertrauensruecknahme.display(g, sitzung.schluessel))
        assertTrue(vertrauen !in neu.namen)
        assertTrue(offen !in neu.gemeldet)
        assertNull(checkNotNull(neu.namen[offen]).let(Zielsitzung::lesen)?.grund)
    }

    @Test
    fun `Werkzeug wird wieder offen statt still bekannt`() {
        val merkmal = Eingriffsmerkmal(
            schluessel = "1:abc",
            status = Eingriffsstatus.GEPRUEFT,
            befunde = setOf(Eingriffsbefund.ROOT_VERWALTUNG),
            vertraut = setOf(Eingriffsbefund.ROOT_VERWALTUNG),
            bindung = "abc",
        )
        val g = Grundlinie(
            bekannt = setOf("de.example.root"),
            gemeldet = setOf("de.example.root"),
            namen = mapOf("de.example.root" to merkmal.text),
        )
        val neu = checkNotNull(Vertrauensruecknahme.werkzeug(g, "de.example.root"))
        val geaendert = checkNotNull(neu.namen["de.example.root"]).let(Eingriffsmerkmal::lesen)
        assertTrue(checkNotNull(geaendert).vertraut.isEmpty())
        assertTrue(geaendert.bekannt.isEmpty())
        assertNull(geaendert.bindung)
        assertTrue("de.example.root" !in neu.gemeldet)
    }

    @Test
    fun `Netzvertrauen loest Bindung und alte Meldemarken`() {
        val marke = Netzmeldemarke(10L, Meldestufe.HINWEIS, Netzbefund.NEUE_ZIELE, 1L)
        val app = Appverkehr(
            meldungen = mapOf(Netzerkennung.NEUE_ZIELE to marke),
            vertraut = setOf(Netzerkennung.NEUE_ZIELE),
            bindung = "abc",
        )
        val neu = checkNotNull(
            Vertrauensruecknahme.netz(Netzverkehrstand(apps = mapOf("de.example.app" to app)), "de.example.app"),
        )
        val geaendert = checkNotNull(neu.apps["de.example.app"])
        assertTrue(geaendert.vertraut.isEmpty())
        assertTrue(geaendert.meldungen.isEmpty())
        assertNull(geaendert.bindung)
        assertEquals(app.domains, geaendert.domains)
    }

    @Test
    fun `Unbekannte Eintraege bleiben unveraendert`() {
        val g = Grundlinie(emptySet())
        assertNull(Vertrauensruecknahme.wlan(g, "fehlt"))
        assertNull(Vertrauensruecknahme.display(g, "fehlt"))
        assertNull(Vertrauensruecknahme.werkzeug(g, "fehlt"))
        assertNull(Vertrauensruecknahme.netz(Netzverkehrstand(), "fehlt"))
        assertEquals(0, g.namen.size)
    }
}

package de.ble1st.vigil.kern.waechter

import de.ble1st.vigil.kern.ereignis.DETAIL
import de.ble1st.vigil.kern.ereignis.Meldestufe
import de.ble1st.vigil.kern.ereignis.TEXT
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProfilWaechterTest {
    private fun stand(
        profile: Int = 1,
        nutzer: Int = 1,
        zusatzprofil: Boolean = false,
        verwaltetesProfil: Boolean = false,
        sperren: Set<ProfilSperre> = emptySet(),
    ) = ProfilStand(profile, nutzer, zusatzprofil, verwaltetesProfil, sperren)

    @Test
    fun `erster Lauf setzt Grundlinie ohne Ereignis und gleicher Stand bleibt still`() {
        val w = WaechterWelt()
        val ist = stand(sperren = ProfilSperre.entries.toSet())
        val p = ProfilWaechter({ ist }, w.umgebung, { true }, {})
        val b = p.laufen()
        assertEquals(0, b.ereignisse)
        assertTrue(w.ereignisse.isEmpty())
        assertEquals(ist, ProfilStand.aus(checkNotNull(w.linien.g.von(Waechter.PROFILE))))
        assertEquals(1, w.zustaende().size)
        val gesetzt = w.linien.g.von(Waechter.PROFILE)?.gesetztWandMs
        w.uhr.weiter(1_000)
        p.laufen()
        assertEquals(gesetzt, w.linien.g.von(Waechter.PROFILE)?.gesetztWandMs)
        assertEquals(1, w.zustaende().size)
        assertTrue(w.ausfaelle().isEmpty())
    }

    @Test
    fun `neue Profile und Nutzer aktualisieren still die Grundlinie fuer den sofortigen Admin-Rueckruf`() {
        val w = WaechterWelt()
        var ist = stand()
        val p = ProfilWaechter({ ist }, w.umgebung, { false }, {})
        p.laufen()
        ist = stand(profile = 2, nutzer = 3)
        val b = p.laufen()
        assertEquals(0, b.ereignisse)
        assertTrue(w.ereignisse.isEmpty())
        assertEquals(ist, ProfilStand.aus(checkNotNull(w.linien.g.von(Waechter.PROFILE))))
        p.laufen()
        assertTrue(w.ereignisse.isEmpty())
    }

    @Test
    fun `entfernte Profile und Nutzer sind nur Hinweise`() {
        val w = WaechterWelt()
        var ist = stand(profile = 2, nutzer = 2)
        val p = ProfilWaechter({ ist }, w.umgebung, { false }, {})
        p.laufen()
        ist = stand()
        p.laufen()
        assertEquals(List(2) { Meldestufe.HINWEIS }, w.ereignisse.map { it.stufe })
    }

    @Test
    fun `Profilwechsel meldet nur die oeffentlich lesbare Lage ohne Klonbehauptung`() {
        val w = WaechterWelt()
        var ist = stand()
        val p = ProfilWaechter({ ist }, w.umgebung, { false }, {})
        p.laufen()
        ist = stand(zusatzprofil = true, verwaltetesProfil = true)
        p.laufen()
        assertEquals(List(2) { Meldestufe.WARNUNG }, w.ereignisse.map { it.stufe })
        assertTrue(w.ereignisse.all { "Klon" !in it.nutzlast.getValue(TEXT) })
        ist = stand()
        p.laufen()
        assertEquals(List(2) { Meldestufe.HINWEIS }, w.ereignisse.takeLast(2).map { it.stufe })
    }

    @Test
    fun `fehlende Soll-Sperre meldet und stösst Abgleich an ohne Soll auch nicht`() {
        val w = WaechterWelt()
        var ist = stand(sperren = ProfilSperre.entries.toSet())
        var addUser = true
        var abgleiche = 0
        val p = ProfilWaechter({ ist }, w.umgebung, { addUser }, { abgleiche++ })
        p.laufen()
        ist = stand(sperren = ProfilSperre.entries.toSet() - ProfilSperre.KLON)
        p.laufen()
        val e = w.ereignisse.single()
        assertEquals(Meldestufe.WARNUNG, e.stufe)
        assertEquals(ProfilSperre.KLON.schluessel, e.nutzlast[DETAIL])
        assertEquals(1, abgleiche)
        p.laufen()
        assertEquals(1, abgleiche)
        addUser = false
        ist = stand(sperren = ProfilSperre.entries.toSet() - ProfilSperre.KLON - ProfilSperre.PRIVAT)
        p.laufen()
        assertEquals(1, w.ereignisse.size)
        assertEquals(1, abgleiche)
        assertEquals(ist, ProfilStand.aus(checkNotNull(w.linien.g.von(Waechter.PROFILE))))
    }

    @Test
    fun `Lesefehler und kaputte Grundlinie schreiben nicht und bleiben sichtbar`() {
        val w = WaechterWelt()
        var lesbar = true
        val ist = stand()
        val p = ProfilWaechter({ if (lesbar) ist else error("unlesbar") }, w.umgebung, { false }, {})
        p.laufen()
        val alt = w.linien.g
        lesbar = false
        val b = p.laufen()
        assertNotNull(b.ausfall)
        assertEquals(alt, w.linien.g)
        assertTrue(w.ereignisse.isEmpty())
        w.linien.g = Grundlinien().mit(Waechter.PROFILE, Grundlinie(emptySet()))
        lesbar = true
        assertNotNull(p.laufen().ausfall)
    }

    @Test
    fun `unlesbares Soll schreibt nicht und ist Ausfall`() {
        val w = WaechterWelt()
        val b = ProfilWaechter({ stand() }, w.umgebung, { error("unlesbar") }, {}).laufen()
        assertEquals("Soll nicht lesbar", b.ausfall)
        assertNull(w.linien.g.von(Waechter.PROFILE))
        assertTrue(w.ereignisse.isEmpty())
    }

    @Test
    fun `entprelltes Ereignis verbraucht die alte Grundlinie nicht`() {
        val w = WaechterWelt()
        var ist = stand(profile = 2)
        val p = ProfilWaechter({ ist }, w.umgebung, { false }, {})
        p.laufen()
        ist = stand()
        val entprellt = Waechterumgebung(
            w.linien,
            w.gesundheit,
            {},
            { w.befunde += it },
            w.uhr,
            verarbeitet = { false },
        )
        ProfilWaechter({ ist }, entprellt, { false }, {}).laufen()
        assertEquals(2, ProfilStand.aus(checkNotNull(w.linien.g.von(Waechter.PROFILE)))?.profile)
        p.laufen()
        assertEquals(1, w.ereignisse.size)
        assertEquals(1, ProfilStand.aus(checkNotNull(w.linien.g.von(Waechter.PROFILE)))?.profile)
    }

    @Test
    fun `Schreibfehler ist Ausfall`() {
        val ablage = object : Grundlinienablage {
            override fun lesen(): Grundlinien = Grundlinien()
            override fun schreiben(g: Grundlinien): Result<Unit> = Result.failure(IllegalStateException("voll"))
        }
        val w = WaechterWelt()
        val u = Waechterumgebung(ablage, w.gesundheit, { w.ereignisse += it }, { w.befunde += it }, w.uhr)
        val b = ProfilWaechter({ stand() }, u, { false }, {}).laufen()
        assertEquals("Grundlinie nicht schreibbar", b.ausfall)
    }
}

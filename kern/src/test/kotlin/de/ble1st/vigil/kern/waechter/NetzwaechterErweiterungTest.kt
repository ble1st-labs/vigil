package de.ble1st.vigil.kern.waechter

import de.ble1st.vigil.kern.ereignis.Ereignisart
import de.ble1st.vigil.kern.ereignis.Meldestufe
import de.ble1st.vigil.kern.ereignis.RICHTUNG
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** F-VPN/Proxy (#21): Wächter- und Bewerter-Tests – TOFU, Übergänge, Stufen. */
class VpnWaechterTest {
    @Test
    fun `erster Lauf setzt Grundlinie ohne Ereignis`() {
        val w = WaechterWelt()
        val p = VpnWaechter({ Vpnstand(true, null, false) }, w.umgebung)
        val b = p.laufen()
        assertEquals(0, b.ereignisse)
        assertTrue(w.ereignisse.isEmpty())
        assertEquals(1, w.zustaende().size)
        assertTrue(w.ausfaelle().isEmpty())
    }

    @Test
    fun `neues VPN meldet WARNUNG und bei gesperrtem Geraet GEFAHR`() {
        val w = WaechterWelt()
        var lage = Vpnstand(false, null, false)
        val p = VpnWaechter({ lage }, w.umgebung)
        p.laufen()
        lage = Vpnstand(true, null, false, gesperrt = true)
        val b = p.laufen()
        assertEquals(1, b.ereignisse)
        assertEquals(Meldestufe.GEFAHR, w.ereignisse.single().stufe)
        assertEquals(Ereignisart.VPN_GEAENDERT, w.ereignisse.single().art)
        assertEquals("aktiviert", w.ereignisse.single().nutzlast[RICHTUNG])
    }

    @Test
    fun `ausgeschaltetes VPN ist nur Zustandszeile und Proxy zaehlt getrennt`() {
        val w = WaechterWelt()
        var lage = Vpnstand(true, null, true)
        val p = VpnWaechter({ lage }, w.umgebung)
        p.laufen()
        lage = Vpnstand(false, null, true)
        val b = p.laufen()
        assertEquals(0, b.ereignisse)
        assertTrue(w.zustaende().any { it.contains("Nicht mehr aktiv") })
        lage = Vpnstand(false, null, false)
        p.laufen()
        assertTrue(w.ereignisse.isEmpty())
    }

    @Test
    fun `nicht lesbare Lage ist ein Ausfall`() {
        val w = WaechterWelt()
        val p = VpnWaechter({ null }, w.umgebung)
        p.laufen()
        assertEquals(1, w.ausfaelle().size)
    }
}

/** F-SIM-Abos (#22): Wächter- und Bewerter-Tests – nur Slot-Nummern, keine Abo-Kennungen. */
class SimaboWaechterTest {
    @Test
    fun `erster Lauf setzt Grundlinie ohne Ereignis`() {
        val w = WaechterWelt()
        val p = SimaboWaechter({ Simabolage(listOf(Simabo(0, true))) }, w.umgebung)
        val b = p.laufen()
        assertEquals(0, b.ereignisse)
        assertTrue(w.ereignisse.isEmpty())
        assertTrue(w.linien.g.von(Waechter.SIM_ABOS)!!.namen.keys.all { it.all { c -> c.isDigit() } })
    }

    @Test
    fun `neues Abo in neuem Slot meldet WARNUNG und bei Sperre GEFAHR`() {
        val w = WaechterWelt()
        var lage = Simabolage(listOf(Simabo(0, true)))
        val p = SimaboWaechter({ lage }, w.umgebung)
        p.laufen()
        lage = Simabolage(listOf(Simabo(0, true), Simabo(1, true)), gesperrt = true)
        val b = p.laufen()
        assertEquals(1, b.ereignisse)
        assertEquals(Meldestufe.GEFAHR, w.ereignisse.single().stufe)
        assertEquals("neu", w.ereignisse.single().nutzlast[de.ble1st.vigil.kern.ereignis.RICHTUNG])
        assertEquals("2", w.ereignisse.single().nutzlast[de.ble1st.vigil.kern.ereignis.SLOT])
    }

    @Test
    fun `entferntes und deaktiviertes Abo sind milde, aktiviertes bei Sperre WARNUNG`() {
        val w = WaechterWelt()
        var lage = Simabolage(listOf(Simabo(0, true), Simabo(1, true)))
        val p = SimaboWaechter({ lage }, w.umgebung)
        p.laufen()
        lage = Simabolage(listOf(Simabo(0, true)), gesperrt = true)
        p.laufen()
        assertEquals(Meldestufe.HINWEIS, w.ereignisse.single().stufe)
        lage = Simabolage(listOf(Simabo(0, false)), gesperrt = true)
        p.laufen()
        assertTrue(w.zustaende().any { it.contains("deaktiviert") })
        lage = Simabolage(listOf(Simabo(0, true)), gesperrt = true)
        p.laufen()
        assertEquals(Meldestufe.WARNUNG, w.ereignisse.last().stufe)
        assertEquals("aktiviert", w.ereignisse.last().nutzlast[de.ble1st.vigil.kern.ereignis.RICHTUNG])
    }

    @Test
    fun `nicht lesbare Lage ist ein Ausfall`() {
        val w = WaechterWelt()
        SimaboWaechter({ null }, w.umgebung).laufen()
        assertEquals(1, w.ausfaelle().size)
    }
}

/** F-Mobilfunk-Stufe (#23): Wächter- und Bewerter-Tests – Herabstufung, Roaming, Stufenzuordnung. */
class FunkstufenWaechterTest {
    @Test
    fun `erster Lauf setzt Grundlinie ohne Ereignis`() {
        val w = WaechterWelt()
        val p = FunkstufenWaechter({ Funklage(Funkstufe.VIER_G, false) }, w.umgebung)
        assertEquals(0, p.laufen().ereignisse)
        assertTrue(w.ereignisse.isEmpty())
    }

    @Test
    fun `Herabstufung meldet WARNUNG und bei Sperre GEFAHR`() {
        val w = WaechterWelt()
        var lage = Funklage(Funkstufe.FUENF_G, false)
        val p = FunkstufenWaechter({ lage }, w.umgebung)
        p.laufen()
        lage = Funklage(Funkstufe.ZWEI_G, false, gesperrt = true)
        val b = p.laufen()
        assertEquals(1, b.ereignisse)
        assertEquals(Ereignisart.FUNK_HERABSTUFUNG, w.ereignisse.single().art)
        assertEquals(Meldestufe.GEFAHR, w.ereignisse.single().stufe)
        assertTrue(w.ereignisse.single().nutzlast[de.ble1st.vigil.kern.ereignis.BEFUND]!!.contains("5G"))
    }

    @Test
    fun `Hochstufung und Roaming-Ende sind nur Zustandszeilen`() {
        val w = WaechterWelt()
        var lage = Funklage(Funkstufe.VIER_G, true)
        val p = FunkstufenWaechter({ lage }, w.umgebung)
        p.laufen()
        lage = Funklage(Funkstufe.FUENF_G, false)
        val b = p.laufen()
        assertEquals(0, b.ereignisse)
        assertTrue(w.zustaende().any { it.contains("hochgestuft") })
        assertTrue(w.zustaende().any { it == "Roaming beendet" })
    }

    @Test
    fun `neues Roaming meldet WARNUNG`() {
        val w = WaechterWelt()
        var lage = Funklage(Funkstufe.VIER_G, false)
        val p = FunkstufenWaechter({ lage }, w.umgebung)
        p.laufen()
        lage = Funklage(Funkstufe.VIER_G, true)
        assertEquals(1, p.laufen().ereignisse)
        assertTrue(w.ereignisse.single().nutzlast[de.ble1st.vigil.kern.ereignis.BEFUND]!!.contains("Roaming"))
    }

    @Test
    fun `Stufenzuordnung aus Netzwerktypen und nicht lesbar ist Ausfall`() {
        assertEquals(Funkstufe.ZWEI_G, Funkstufe.von(1))
        assertEquals(Funkstufe.DREI_G, Funkstufe.von(9))
        assertEquals(Funkstufe.VIER_G, Funkstufe.von(13))
        assertEquals(Funkstufe.FUENF_G, Funkstufe.von(20))
        assertEquals(null, Funkstufe.von(99))
        val w = WaechterWelt()
        FunkstufenWaechter({ null }, w.umgebung).laufen()
        assertEquals(1, w.ausfaelle().size)
    }
}

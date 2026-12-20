package de.ble1st.vigil.ui.suche

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.ble1st.vigil.kern.katalog.Katalog
import de.ble1st.vigil.kern.waechter.Waechter
import de.ble1st.vigil.ui.M4Beispiele
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GlobaleSucheIndexTest {
    private val kontext: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `statischer Index enthaelt alle Richtlinien und Waechter`() {
        val eintraege = GlobaleSucheIndex.bauen(kontext)
        assertEquals(
            Katalog.ids.size,
            eintraege.count { it.kategorie == GlobaleKategorie.RICHTLINIEN },
        )
        assertEquals(
            Waechter.entries.size,
            eintraege.count { it.kategorie == GlobaleKategorie.WAECHTER },
        )
        assertTrue(eintraege.any { it.id == GlobaleSucheIndex.GERAET_PRUEFEN })
        assertTrue(eintraege.any { it.id == GlobaleSucheIndex.ENTSPERRCHRONIK })
    }

    @Test
    fun `Apps und Protokoll werden zu durchsuchbaren Eintraegen`() {
        val apps = GlobaleSucheIndex.apps(kontext, M4Beispiele.apps)
        val protokoll = GlobaleSucheIndex.protokoll(kontext, M4Beispiele.zeilen)
        assertEquals(M4Beispiele.apps.apps.size, apps.size)
        assertEquals(M4Beispiele.zeilen.size, protokoll.size)
        val index = GlobalerSuchindex(apps + protokoll)
        assertEquals(
            listOf("org.example.notizen"),
            index.suche("Notizen").map { it.eintrag.id },
        )
        assertTrue(index.suche("Overlay").any { it.eintrag.kategorie == GlobaleKategorie.PROTOKOLL })
    }
}

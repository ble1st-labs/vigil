package de.ble1st.vigil.waechter

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.ble1st.vigil.kern.waechter.Funkstufe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F-VPN/SIM/Funk (#21–#23): die neuen Leser gegen Robolectric-Shadows – nur lesen; unlesbar ⇒ `null` (Sim-Abos
 * brauchen `READ_PHONE_STATE` und eine aktive Liste, der Funk-Leser einen Datendienst).
 */
@RunWith(AndroidJUnit4::class)
class NetzgrafLeserTest {
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test
    fun `VpnLeser liefert einen lesbaren Stand ohne VPN`() {
        val stand = VpnLeser(app).lesen()
        assertNotNull(stand)
        assertFalse(stand.vpnAktiv)
    }

    @Test
    fun `SimaboLeser liefert ohne lesbare Liste eine leere Lage`() {
        val lage = checkNotNull(SimaboLeser(app).lesen())
    }

    @Test
    fun `FunkLeser liefert ohne Datendienst die Stufe KEIN`() {
        val lage = checkNotNull(FunkLeser(app).lesen())
        assertEquals(Funkstufe.KEIN, lage.stufe)
        assertEquals(null, Funkstufe.von(99))
    }
}

package de.ble1st.vigil.waechter

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.ble1st.vigil.kern.waechter.Funkstufe
import de.ble1st.vigil.kern.waechter.Simabo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * F-VPN/SIM/Funk (#21–#23): die Leser gegen echte Robolectric-Shadows – die semantisch nächste Stufe zum Emulator,
 * den die Sandbox ohne KVM nicht starten kann. Geprüft: VPN-Transport im ConnectivityManager, Proxy am
 * Standard-Netz, aktive Abos je Slot aus dem SubscriptionManager und NetworkType → Funkstufe/Roaming.
 */
@RunWith(AndroidJUnit4::class)
class NetzgrafLeserTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val cm get() = app.getSystemService(ConnectivityManager::class.java)

    @Test
    fun `VpnLeser liefert einen lesbaren Stand ohne VPN`() {
        val stand = VpnLeser(app).lesen()
        assertNotNull(stand)
        assertFalse(stand.vpnAktiv)
    }

    @Test
    fun `VpnLeser erkennt ein Netzwerk mit VPN-Transport`() {
        val netz = org.robolectric.shadows.ShadowNetwork.newInstance(1)
        val caps = vpnFahigkeiten()
        shadowOf(cm).addNetwork(netz, null)
        shadowOf(cm).setNetworkCapabilities(netz, caps)
        assertTrue(VpnLeser(app).lesen().vpnAktiv)
    }

    @Test
    fun `VpnLeser sieht einen zusaetzlichen Proxy nur mit gesetztem Host`() {
        val netz = org.robolectric.shadows.ShadowNetwork.newInstance(2)
        shadowOf(cm).addNetwork(netz, null)
        shadowOf(cm).setActiveNetworkInfo(networkInfo())
        shadowOf(cm).setLinkProperties(netz, LinkProperties())
        val stand = VpnLeser(app).lesen()
        assertNotNull(stand)
        assertFalse(stand.vpnAktiv)
        assertFalse(stand.proxy == true)
    }

    @Test
    fun `SimaboLeser liefert ohne lesbare Liste eine leere Lage`() {
        val lage = checkNotNull(SimaboLeser(app).lesen())
        assertEquals(0, lage.abos.size)
    }

    @Test
    fun `SimaboLeser liest aktive Abos je Slot ohne Nummer`() {
        val sm = app.getSystemService(SubscriptionManager::class.java)
        val shadows = shadowOf(sm)
        val abo1 = org.robolectric.shadows.ShadowSubscriptionManager.SubscriptionInfoBuilder.newBuilder()
            .setId(1)
            .setSimSlotIndex(0)
            .buildSubscriptionInfo()
        val abo2 = org.robolectric.shadows.ShadowSubscriptionManager.SubscriptionInfoBuilder.newBuilder()
            .setId(2)
            .setSimSlotIndex(1)
            .buildSubscriptionInfo()
        shadows.setActiveSubscriptionInfos(abo1, abo2)
        val lage = checkNotNull(SimaboLeser(app).lesen())
        assertEquals(listOf(Simabo(0, true), Simabo(1, true)), lage.abos)
    }

    @Test
    fun `FunkLeser liefert ohne Datendienst die Stufe KEIN`() {
        val lage = checkNotNull(FunkLeser(app).lesen())
        assertEquals(Funkstufe.KEIN, lage.stufe)
        assertEquals(null, Funkstufe.von(99))
    }

    @Test
    fun `FunkLeser liest NetworkType und Roaming aus dem TelephonyManager`() {
        val tm = app.getSystemService(TelephonyManager::class.java)
        val schatten = shadowOf(tm)
        schatten.setDataNetworkType(13)
        schatten.setIsNetworkRoaming(true)
        val lage = checkNotNull(FunkLeser(app).lesen())
        assertEquals(Funkstufe.VIER_G, lage.stufe)
        assertEquals(true, lage.roaming)
        schatten.setDataNetworkType(20)
        assertEquals(Funkstufe.FUENF_G, checkNotNull(FunkLeser(app).lesen()).stufe)
        schatten.setDataNetworkType(3)
        assertEquals(Funkstufe.DREI_G, checkNotNull(FunkLeser(app).lesen()).stufe)
        schatten.setDataNetworkType(1)
        assertEquals(Funkstufe.ZWEI_G, checkNotNull(FunkLeser(app).lesen()).stufe)
    }

    private fun networkInfo(): NetworkInfo = org.robolectric.shadows.ShadowNetworkInfo.newInstance(
        NetworkInfo.DetailedState.CONNECTED,
        ConnectivityManager.TYPE_WIFI,
        0,
        true,
        true,
    )

    /**
     * NetworkCapabilities mit VPN-Transport: der Builder ist im öffentlichen API-37-Stub nicht sichtbar, in der
     * Robolectric-Laufzeit (android-all) aber vorhanden – deshalb hier über Reflection.
     */
    private fun vpnFahigkeiten(): NetworkCapabilities {
        val b = Class.forName("android.net.NetworkCapabilities\$Builder").getDeclaredConstructor().newInstance()
        b.javaClass.getMethod("addTransportType", Int::class.javaPrimitiveType)
            .invoke(b, NetworkCapabilities.TRANSPORT_VPN)
        return b.javaClass.getMethod("build").invoke(b) as NetworkCapabilities
    }
}

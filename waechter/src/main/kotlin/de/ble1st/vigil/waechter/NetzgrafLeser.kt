package de.ble1st.vigil.waechter

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import de.ble1st.vigil.kern.waechter.Funklage
import de.ble1st.vigil.kern.waechter.Funkstufe
import de.ble1st.vigil.kern.waechter.Simabo
import de.ble1st.vigil.kern.waechter.Simabolage
import de.ble1st.vigil.kern.waechter.Vpnstand
import de.ble1st.vigil.kern.waechter.WaechterLeser

/**
 * **F-VPN/Proxy (Leser):** nur Zustände – ein aktives VPN-Netz (`ConnectivityManager`, `TRANSPORT_VPN`), ein
 * gesetzter System-Proxy (`httpProxy` des Standardnetzes) und ob das Gerät gesperrt ist. Always-on-VPN liest Vigil
 * nur für das eigene Paket (`DevicePolicyManager.isAlwaysOnVpnLockdownEnabled`, Device Owner); ein fremdes
 * Always-on-**einer anderen App** bleibt unsichtbar (Grenze der öffentlichen API, kein Hidden-Zugriff). Kein
 * Verkehr, keine Ziele, keine VPN-App.
 */
class VpnLeser(context: Context) : WaechterLeser<Vpnstand> {
    private val app: Context = context.applicationContext

    override fun lesen(): Vpnstand {
        val dienst = app.getSystemService(ConnectivityManager::class.java)
        val netze = runCatching { dienst?.allNetworks.orEmpty() }.getOrDefault(emptyArray())
        val vpnAktiv = netze.any { n ->
            runCatching {
                dienst?.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }.getOrDefault(false)
        }
        val proxy = runCatching {
            dienst?.getNetworkCapabilities(dienst.activeNetwork)?.let { dienst.getLinkProperties(dienst.activeNetwork) }
                ?.httpProxy?.let { !it.host.isNullOrEmpty() } == true
        }.getOrNull()
        val gesperrt = runCatching { app.getSystemService(KeyguardManager::class.java)?.isDeviceLocked }.getOrNull()
        return Vpnstand(vpnAktiv, null, proxy, gesperrt)
    }
}

/**
 * **F-SIM-Abos (Leser):** aktive Abos je Slot (`SubscriptionManager.activeSubscriptionInfoList`, Recht
 * `READ_PHONE_STATE` – Vigil gewährt es sich als Device Owner selbst). Gespeichert wird **nur die Slot-Nummer**;
 * Rufnummer, IMSI, ICCID und Anzeigenamen liest Vigil bewusst nicht.
 */
class SimaboLeser(context: Context) : WaechterLeser<Simabolage> {
    private val app: Context = context.applicationContext

    override fun lesen(): Simabolage? {
        @Suppress("MissingPermission") // READ_PHONE_STATE gewährt sich Vigil als Device Owner selbst (F-SIM-Abos)
        val abos = runCatching {
            app.getSystemService(SubscriptionManager::class.java)?.activeSubscriptionInfoList
        }.getOrNull() ?: return null
        val gesperrt = runCatching { app.getSystemService(KeyguardManager::class.java)?.isDeviceLocked }.getOrNull()
        return Simabolage(abos.map { it.alsSimabo() }, gesperrt)
    }

    private fun SubscriptionInfo.alsSimabo(): Simabo = Simabo(simSlotIndex, true)
}

/**
 * **F-Mobilfunk-Stufe (Leser):** Generation des Datendiensts (`TelephonyManager.dataNetworkType`, grob nach
 * [Funkstufe.von]) und Roaming-Zustand. Keine Funkzellen, Standorte oder Zell-IDs. `null` (nicht lesbar) ⇒
 * Ausfall des Wächters – nie „kein Dienst“.
 */
class FunkLeser(context: Context) : WaechterLeser<Funklage> {
    private val app: Context = context.applicationContext

    // READ_PHONE_STATE gewährt sich Vigil als Device Owner selbst (F-Mobilfunk-Stufe)
    @SuppressLint("MissingPermission")
    override fun lesen(): Funklage? {
        val dienst = app.getSystemService(TelephonyManager::class.java)
        val typ = runCatching { dienst?.dataNetworkType }.getOrNull() ?: return null
        val roaming = runCatching { dienst?.isNetworkRoaming }.getOrNull()
        val gesperrt = runCatching { app.getSystemService(KeyguardManager::class.java)?.isDeviceLocked }.getOrNull()
        return Funklage(Funkstufe.von(typ), roaming, gesperrt)
    }
}

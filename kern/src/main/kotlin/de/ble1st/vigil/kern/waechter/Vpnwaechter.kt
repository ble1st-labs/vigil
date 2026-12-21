package de.ble1st.vigil.kern.waechter

import de.ble1st.vigil.kern.ereignis.BEFUND
import de.ble1st.vigil.kern.ereignis.DETAIL
import de.ble1st.vigil.kern.ereignis.Ereignis
import de.ble1st.vigil.kern.ereignis.Ereignisart
import de.ble1st.vigil.kern.ereignis.Meldestufe
import de.ble1st.vigil.kern.ereignis.RICHTUNG

// ---------------------------------------------------------------------------------------------------------------
// F-VPN/Proxy (Nutzerauftrag 21.12.2026, Vorschlag Nr. 21)
// ---------------------------------------------------------------------------------------------------------------

/**
 * **F-VPN/Proxy: was der Leser sieht** (nur Zustände, nie Verkehrs- oder Zielinhalte).
 *
 * @property vpnAktiv ein fremdes VPN-Netz ist aktiv (`ConnectivityManager`, Transport `TRANSPORT_VPN`).
 * @property immerAn Always-on-VPN mit Lockdown aktiv (`DevicePolicyManager`, nur für das eigene Paket lesbar;
 *   `null` = nicht lesbar).
 * @property proxy ein System-Proxy ist gesetzt (`LinkProperties.httpProxy` des Standardnetzes; `null` = nicht lesbar).
 * @property gesperrt das Gerät ist gesperrt (`null` = nicht lesbar).
 */
data class Vpnstand(
    val vpnAktiv: Boolean,
    val immerAn: Boolean?,
    val proxy: Boolean?,
    val gesperrt: Boolean? = null,
) {
    companion object {
        /** Was aktiv wurde – Detail der Meldung und Schlüssel der Grundlinie. */
        const val DETAIL_VPN: String = "VPN"
        const val DETAIL_IMMER_AN: String = "Always-on-VPN"
        const val DETAIL_PROXY: String = "Proxy"
    }
}

/**
 * **F-VPN/Proxy: Ergebnis einer Bewertung** – Meldungen je Übergang, neue Grundlinie.
 */
data class Vpnbefund(
    val grundlinie: Grundlinie,
    val ersterLauf: Boolean,
    val meldungen: List<Vpnmeldung>,
)

/** Eine gemeldete Änderung: was ([detail]) und wohin ([an]); [an] = `false` heißt deaktiviert. */
data class Vpnmeldung(val detail: String, val an: Boolean, val stufe: Meldestufe, val text: String)

/**
 * **F-VPN/Proxy: Bewerter des VPN-Wächters** (rein).
 *
 * * **Grundlinie (TOFU):** der erste Lauf übernimmt den Ist ohne Meldung.
 * * **aus → an** ⇒ `VPN_GEAENDERT`, **WARNUNG**, **GEFAHR** bei gesperrtem Gerät (heimlich eingerichtetes VPN oder
 *   Proxy leitet Daten um – am gesperrten Gerät kommt das nicht vom Nutzer); je [Vpnstand.DETAIL_VPN],
 *   [Vpnstand.DETAIL_IMMER_AN], [Vpnstand.DETAIL_PROXY] ein eigenes Ereignis.
 * * **an → aus** ⇒ Zustandszeile (HINWEIS), kein Alarm.
 */
object VpnBewerter {
    fun bewerten(alt: Grundlinie?, lage: Vpnstand, wandMs: Long): Vpnbefund {
        val erster = alt == null
        val vorher = alt?.bekannt.orEmpty()
        val an = listOfNotNull(
            if (lage.vpnAktiv) Vpnstand.DETAIL_VPN else null,
            lage.immerAn?.takeIf { it }?.let { Vpnstand.DETAIL_IMMER_AN },
            lage.proxy?.takeIf { it }?.let { Vpnstand.DETAIL_PROXY },
        ).toSet()
        val meldungen = if (erster) {
            emptyList()
        } else {
            (an - vorher).sorted().map { detail -> meldung(detail, lage.gesperrt) }
        }
        val grundlinie = Grundlinie(bekannt = an, gesetztWandMs = alt?.gesetztWandMs ?: wandMs)
        return Vpnbefund(grundlinie, erster, meldungen)
    }

    private fun meldung(detail: String, gesperrt: Boolean?): Vpnmeldung {
        val stufe = if (gesperrt == true) Meldestufe.GEFAHR else Meldestufe.WARNUNG
        val text = "Neu aktiv: $detail" + if (gesperrt == true) " (Gerät war gesperrt)" else ""
        return Vpnmeldung(detail, true, stufe, text)
    }
}

/**
 * **F-VPN/Proxy: VPN-Wächter** (`Waechter.VPN`, Ereignisart `VPN_GEAENDERT`). Leser `:waechter/VpnLeser`
 * (aktives VPN-Netz, Always-on-VPN-Lockdown, System-Proxy, Keyguard), Bewerter [VpnBewerter], Grundlinie in
 * `waechter/grundlinien.json`. Meldet **nur Zustandswechsel** – kein Verkehr, keine Ziele, keine VPN-App (Android
 * nennt sie über die öffentliche API nicht zuverlässig). Auslöser: Dienststart und der 6-h-Takt.
 */
class VpnWaechter(
    private val leser: WaechterLeser<Vpnstand>,
    private val u: Waechterumgebung,
) : Waechterlauf {
    override val waechter: Waechter = Waechter.VPN_PROXYS

    override fun laufen(): Laufbericht {
        val lage = runCatching { leser.lesen() }.getOrNull()
        val alle = runCatching { u.ablage.lesen() }.getOrNull()
        return when {
            lage == null -> u.ausfall(waechter, "VPN-Lage nicht lesbar")
            alle == null -> u.ausfall(waechter, "Grundlinie nicht lesbar")
            else -> bewerten(lage, alle)
        }
    }

    private fun bewerten(lage: Vpnstand, alle: Grundlinien): Laufbericht {
        val alt = alle.von(waechter)
        val vorher = alt?.bekannt.orEmpty()
        val b = VpnBewerter.bewerten(alt, lage, u.uhr.wandMs())
        val gespeichert = u.ablage.schreiben(alle.mit(waechter, b.grundlinie)).isSuccess
        if (b.ersterLauf) u.zustand(waechter, grundlinientext(lage))
        (vorher - b.grundlinie.bekannt).sorted().forEach { d -> u.zustand(waechter, "Nicht mehr aktiv: $d") }
        b.meldungen.forEach { m ->
            u.ereignis(
                Ereignis(
                    Ereignisart.VPN_GEAENDERT,
                    u.uhr.wandMs(),
                    u.uhr.laufMs(),
                    waechter.titel,
                    nutzlast(m),
                    m.stufe,
                ),
            )
        }
        if (!gespeichert) return u.ausfall(waechter, "Grundlinie nicht schreibbar")
        u.gesundheit.erfolg(waechter)
        val text = "vpn=${lage.vpnAktiv} immerAn=${lage.immerAn} proxy=${lage.proxy}"
        return Laufbericht(waechter, text, b.meldungen.size)
    }

    private fun nutzlast(m: Vpnmeldung): Map<String, String> =
        mapOf(RICHTUNG to if (m.an) "aktiviert" else "deaktiviert", DETAIL to m.detail)

    companion object {
        private const val LEER: String = "kein VPN, kein Proxy"

        fun grundlinientext(lage: Vpnstand): String {
            val teile = listOfNotNull(
                "VPN ${if (lage.vpnAktiv) "aktiv" else "aus"}",
                lage.immerAn?.let { "Always-on ${if (it) "an" else "aus"}" },
                lage.proxy?.let { "Proxy ${if (it) "gesetzt" else "frei"}" },
            )
            return "Grundlinie gesetzt: ${teile.joinToString(", ").ifEmpty { LEER }}"
        }
    }
}

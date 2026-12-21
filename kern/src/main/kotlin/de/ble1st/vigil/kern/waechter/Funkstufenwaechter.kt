package de.ble1st.vigil.kern.waechter

import de.ble1st.vigil.kern.ereignis.BEFUND
import de.ble1st.vigil.kern.ereignis.Ereignis
import de.ble1st.vigil.kern.ereignis.Ereignisart
import de.ble1st.vigil.kern.ereignis.Meldestufe

// ---------------------------------------------------------------------------------------------------------------
// F-Mobilfunk-Stufe (Nutzerauftrag 21.12.2026, Vorschlag Nr. 23)
// ---------------------------------------------------------------------------------------------------------------

/**
 * **F-Mobilfunk-Stufe: die Generation des Datendiensts** – grob genug, um Herabstufungen (etwa 5G → 3G als
 * Auffang-Netz eines IMSI-Catchers) zu erkennen, ohne Funkzellen oder Standorte zu speichern.
 */
enum class Funkstufe(val wert: Int) {
    KEIN(0),
    ZWEI_G(1),
    DREI_G(2),
    VIER_G(3),
    FUENF_G(4),
    ;

    companion object {
        /**
         * Aus `TelephonyManager.dataNetworkType` (NetworkType-Nummern) – unbekannt ⇒ `null`. Die Nummern sind
         * die stabilen `TelephonyManager.NETWORK_TYPE_*`-Werte, die Android selbst meldet.
         */
        @Suppress("MagicNumber") // NETWORK_TYPE_-Konstanten von Android, nicht frei gewählte Zahlen
        fun von(netzwerkTyp: Int): Funkstufe? = when (netzwerkTyp) {
            1, 2, 4, 7, 11, 16 -> ZWEI_G
            3, 5, 6, 8, 9, 10, 12, 14, 15, 17 -> DREI_G
            13, 18, 19 -> VIER_G
            20 -> FUENF_G
            0 -> KEIN
            else -> null
        }
    }
}

/** **F-Mobilfunk-Stufe: was der Leser sieht** – Stufe, Roaming, gesperrt (`null` = nicht lesbar). */
data class Funklage(val stufe: Funkstufe?, val roaming: Boolean?, val gesperrt: Boolean? = null)

/**
 * **F-Mobilfunk-Stufe: Ergebnis einer Bewertung.**
 *
 * @property herabgestuft die Stufe ist gegenüber der Grundlinie gesunken (Meldung).
 * @property roamingNeu Roaming ist neu dazugekommen (Meldung).
 */
data class Funkbefund(
    val grundlinie: Grundlinie,
    val ersterLauf: Boolean,
    val herabgestuft: Boolean,
    val roamingNeu: Boolean,
    val text: String,
)

/**
 * **F-Mobilfunk-Stufe: Bewerter des Mobilfunk-Stufen-Wächters** (rein).
 *
 * * **Grundlinie (TOFU):** der erste Lauf übernimmt den Ist ohne Meldung (`Grundlinie.namen`: `s=<Nummer>` Stufe,
 *   `r=1` Roaming). Öffentliche API-Grenze: die Nummer der Stufe ist OEM-abhängig grob (`dataNetworkType`), nicht
 *   jede Herabstufung ist sichtbar; Funkzellen und Standorte speichert Vigil nie.
 * * **Herabstufung** (Stufe sinkt, etwa 5G/4G → 3G/2G) ⇒ `FUNK_HERABSTUFUNG`, **WARNUNG** (bei gesperrtem Gerät
 *   **GEFAHR**) – ein Aufcatch-Netz drückt die Generation oft sichtbar herab.
 * * **Roaming an** (ohne Grenzwanderung im Bestand) ⇒ `FUNK_HERABSTUFUNG`, Befund „Roaming“, **WARNUNG** –
 *   unerwartetes Roaming leitet SMS und Anrufe über fremde Netze.
 * * Heraufstufung, Roaming aus ⇒ Zustandszeile, kein Alarm.
 */
object FunkBewerter {
    fun bewerten(alt: Grundlinie?, lage: Funklage, wandMs: Long): Funkbefund {
        val erster = alt == null
        val altStufe = alt?.namen?.get(STUFE)?.let { Funkstufe.entries.firstOrNull { f -> "${f.wert}" == it } }
        val altRoaming = alt?.namen?.get(ROAMING) == "1"
        val stufeText = lage.stufe?.wert?.toString()
        val namen = listOfNotNull(
            stufeText?.let { STUFE to it },
            lage.roaming?.let { ROAMING to if (it) "1" else "0" },
        ).toMap()
        val grundlinie = Grundlinie(bekannt = namen.keys, namen = namen, gesetztWandMs = alt?.gesetztWandMs ?: wandMs)
        val herab = !erster && altStufe != null && lage.stufe != null && lage.stufe.wert < altStufe.wert
        val roamingNeu = !erster && lage.roaming == true && !altRoaming
        val text = if (herab) {
            "Mobilfunk herabgestuft: ${titel(altStufe!!)} → ${titel(lage.stufe!!)}"
        } else if (roamingNeu) {
            "Roaming aktiv – Gerät meldet sich in einem fremden Netz an"
        } else {
            ""
        }
        return Funkbefund(grundlinie, erster, herab, roamingNeu, text)
    }

    const val STUFE: String = "stufe"
    const val ROAMING: String = "roaming"

    private val TITEL: Map<Int, String> =
        mapOf(0 to "kein Dienst", 1 to "2G", 2 to "3G", 3 to "4G", 4 to "5G")

    /** Anzeigename einer Stufe (Meldungs- und Zustandstexte). */
    fun titel(f: Funkstufe): String = TITEL[f.wert] ?: "?"
}

/**
 * **F-Mobilfunk-Stufe: Mobilfunk-Stufen-Wächter** (`Waechter.FUNKSTUFE`, Ereignisart `FUNK_HERABSTUFUNG`).
 * Leser `:waechter/FunkLeser` (`TelephonyManager.dataNetworkType`, Roaming, Keyguard), Bewerter [FunkBewerter].
 * Keine Funkzellen, Standorte oder Zell-IDs – nur Stufe und Roaming-Zustand.
 */
class FunkstufenWaechter(
    private val leser: WaechterLeser<Funklage>,
    private val u: Waechterumgebung,
) : Waechterlauf {
    override val waechter: Waechter = Waechter.FUNKSTUFE

    override fun laufen(): Laufbericht {
        val lage = runCatching { leser.lesen() }.getOrNull()
        val alle = runCatching { u.ablage.lesen() }.getOrNull()
        return when {
            lage == null -> u.ausfall(waechter, "Mobilfunk-Stufe nicht lesbar (kein Mobilfunk oder Recht fehlt)")
            alle == null -> u.ausfall(waechter, "Grundlinie nicht lesbar")
            else -> bewerten(lage, alle)
        }
    }

    private fun bewerten(lage: Funklage, alle: Grundlinien): Laufbericht {
        val alt = alle.von(waechter)
        val b = FunkBewerter.bewerten(alt, lage, u.uhr.wandMs())
        val gespeichert = u.ablage.schreiben(alle.mit(waechter, b.grundlinie)).isSuccess
        zustandszeilen(alt, lage, b.ersterLauf)
        if (b.herabgestuft || b.roamingNeu) {
            val stufe = if (lage.gesperrt == true && b.herabgestuft) Meldestufe.GEFAHR else Meldestufe.WARNUNG
            u.ereignis(
                Ereignis(
                    Ereignisart.FUNK_HERABSTUFUNG,
                    u.uhr.wandMs(),
                    u.uhr.laufMs(),
                    waechter.titel,
                    mapOf(BEFUND to b.text),
                    stufe,
                ),
            )
        }
        if (!gespeichert) return u.ausfall(waechter, "Grundlinie nicht schreibbar")
        u.gesundheit.erfolg(waechter)
        return Laufbericht(waechter, "stufe=${lage.stufe} roaming=${lage.roaming}", if (b.herabgestuft ||
            b.roamingNeu) 1 else 0)
    }

    /** Zustandszeilen des Laufs: erste Grundlinie, Hochstufung, Roaming-Ende – nie ein Alarm. */
    private fun zustandszeilen(alt: Grundlinie?, lage: Funklage, ersterLauf: Boolean) {
        if (ersterLauf) {
            u.zustand(waechter, "Grundlinie gesetzt: ${lage.stufe?.let { FunkBewerter.titel(it) } ?: "unbekannt"}" +
                ", Roaming ${lage.roaming ?: "?"}")
        }
        val altStufe = alt?.namen?.get(FunkBewerter.STUFE)?.let(::stufe)
        if (!ersterLauf && hochgestuft(altStufe, lage.stufe)) {
            u.zustand(
                waechter,
                "Mobilfunk hochgestuft: ${FunkBewerter.titel(altStufe!!)} → ${FunkBewerter.titel(lage.stufe!!)}",
            )
        }
        if (!ersterLauf && lage.roaming == false && alt?.namen?.get(FunkBewerter.ROAMING) == "1") {
            u.zustand(waechter, "Roaming beendet")
        }
    }

    private fun stufe(text: String): Funkstufe? = Funkstufe.entries.firstOrNull { it.wert.toString() == text }

    private fun hochgestuft(alt: Funkstufe?, ist: Funkstufe?): Boolean =
        alt != null && ist != null && ist.wert > alt.wert
}

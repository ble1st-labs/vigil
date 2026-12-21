package de.ble1st.vigil.kern.waechter

import de.ble1st.vigil.kern.ereignis.Ereignis
import de.ble1st.vigil.kern.ereignis.Ereignisart
import de.ble1st.vigil.kern.ereignis.Meldestufe
import de.ble1st.vigil.kern.ereignis.RICHTUNG
import de.ble1st.vigil.kern.ereignis.SLOT

// ---------------------------------------------------------------------------------------------------------------
// F-SIM-Abos (Nutzerauftrag 21.12.2026, Vorschlag Nr. 22)
// ---------------------------------------------------------------------------------------------------------------

/**
 * **F-SIM-Abos: ein Abo je SIM-Slot** – nur Slot und Zustand; **keine** Rufnummer, IMEI oder ICCID.
 *
 * @property slot SIM-Slot, 0-basiert; angezeigt wird `slot + 1`.
 * @property aktiv das Abo ist aktiviert (`SubscriptionInfo` aktiv in diesem Slot).
 */
data class Simabo(val slot: Int, val aktiv: Boolean)

/** **F-SIM-Abos: was der Leser sieht** – Abos je Slot und ob das Gerät gesperrt ist (`null` = nicht lesbar). */
data class Simabolage(val abos: List<Simabo>, val gesperrt: Boolean? = null)

/** Eine gemeldete Änderung je Slot: [richtung] „neu“/„entfernt“/„aktiviert“. */
data class Simabomeldung(val slot: Int, val richtung: String, val stufe: Meldestufe, val text: String)

/** **F-SIM-Abos: Ergebnis einer Bewertung.** */
data class Simabobefund(
    val grundlinie: Grundlinie,
    val ersterLauf: Boolean,
    val meldungen: List<Simabomeldung>,
    val deaktiviert: List<Int>,
)

/**
 * **F-SIM-Abos: Bewerter des SIM-Abo-Wächters** (rein).
 *
 * * **Grundlinie (TOFU):** der erste Lauf übernimmt den Ist ohne Meldung. Schlüssel ist nur der Slot
 *   (`Grundlinie.namen`: `a=1` aktiv, `a=0` inaktiv) – nie eine Abo- oder Geräte-Kennung.
 * * **Neues Abo** in einem bisher freien Slot ⇒ `SIM_ABO_GEAENDERT`, Richtung „neu“, **WARNUNG** (bei gesperrtem
 *   Gerät **GEFAHR**).
 * * **Entferntes Abo** ⇒ Richtung „entfernt“, **HINWEIS** – Überschneidung mit dem SIM-Notschalter bleibt dort
 *   (der zählt nur seine eigene SIM; hier zählt der Abo-Bestand je Slot).
 * * **Aktiviertes** Abo (inaktiv → aktiv) ⇒ Richtung „aktiviert“, **WARNUNG** bei gesperrtem Gerät, sonst HINWEIS;
 * * **deaktiviert** (aktiv → inaktiv) ⇒ nur Zustandszeile.
 */
object SimaboBewerter {
    fun bewerten(alt: Grundlinie?, lage: Simabolage, wandMs: Long): Simabobefund {
        val erster = alt == null
        val vorher = alt?.namen.orEmpty()
        val ist = lage.abos.sortedBy { it.slot }.associate { it.slot.toString() to if (it.aktiv) AKTIV else INAKTIV }
        val meldungen = mutableListOf<Simabomeldung>()
        val deaktiviert = mutableListOf<Int>()
        if (!erster) {
            ist.forEach { (slot, zustand) ->
                uebergang(slot.toInt(), vorher[slot], zustand, lage.gesperrt)?.let(meldungen::add)
                if (vorher[slot] == AKTIV && zustand == INAKTIV) deaktiviert.add(slot.toInt())
            }
            (vorher.keys - ist.keys).sorted().forEach { meldungen.add(meldung(it.toInt(), ENTFERNT, null)) }
        }
        val grundlinie = Grundlinie(
            bekannt = ist.keys,
            gemeldet = emptySet(),
            namen = ist,
            gesetztWandMs = alt?.gesetztWandMs ?: wandMs,
        )
        return Simabobefund(grundlinie, erster, meldungen, deaktiviert)
    }

    /** Ein Slot gegen seinen vorherigen Zustand; `null` = still (bleibt Zustandszeile beim Aufrufer). */
    private fun uebergang(slot: Int, alt: String?, zustand: String, gesperrt: Boolean?): Simabomeldung? = when (alt) {
        null -> meldung(slot, NEU, gesperrt)
        INAKTIV -> if (zustand == AKTIV) meldung(slot, AKTIVIERT, gesperrt) else null
        else -> null
    }

    private fun meldung(slot: Int, richtung: String, gesperrt: Boolean?): Simabomeldung {
        val stufe = when (richtung) {
            NEU -> if (gesperrt == true) Meldestufe.GEFAHR else Meldestufe.WARNUNG
            AKTIVIERT -> if (gesperrt == true) Meldestufe.WARNUNG else Meldestufe.HINWEIS
            else -> Meldestufe.HINWEIS
        }
        val text = when (richtung) {
            NEU -> "Neues SIM-Abo in Slot ${slot + 1}" + if (gesperrt == true) " (Gerät war gesperrt)" else ""
            AKTIVIERT -> "SIM-Abo in Slot ${slot + 1} aktiviert"
            else -> "SIM-Abo aus Slot ${slot + 1} entfernt"
        }
        return Simabomeldung(slot, richtung, stufe, text)
    }

    const val AKTIV: String = "a=1"
    const val INAKTIV: String = "a=0"
    const val NEU: String = "neu"
    const val ENTFERNT: String = "entfernt"
    const val AKTIVIERT: String = "aktiviert"
}

/**
 * **F-SIM-Abos: SIM-Abo-Wächter** (`Waechter.SIM_ABOS`, Ereignisart `SIM_ABO_GEAENDERT`). Leser
 * `:waechter/SimaboLeser` (aktive `SubscriptionInfo`s, nur Slot-Nummern; Keyguard), Bewerter [SimaboBewerter].
 * Keine Rufnummer, IMEI oder ICCID – Android liefert sie über die öffentliche API, Vigil speichert sie nicht.
 * Abgrenzung zur F-Rufumleitung: dort zählt der Umleitungs-Indikator je Abo, hier der Abo-Bestand je Slot.
 */
class SimaboWaechter(
    private val leser: WaechterLeser<Simabolage>,
    private val u: Waechterumgebung,
) : Waechterlauf {
    override val waechter: Waechter = Waechter.SIM_ABOS

    override fun laufen(): Laufbericht {
        val lage = runCatching { leser.lesen() }.getOrNull()
        val alle = runCatching { u.ablage.lesen() }.getOrNull()
        return when {
            lage == null -> u.ausfall(waechter, "SIM-Abos nicht lesbar (Recht „Telefonstatus lesen“ fehlt?)")
            alle == null -> u.ausfall(waechter, "Grundlinie nicht lesbar")
            else -> bewerten(lage, alle)
        }
    }

    private fun bewerten(lage: Simabolage, alle: Grundlinien): Laufbericht {
        val alt = alle.von(waechter)
        val b = SimaboBewerter.bewerten(alt, lage, u.uhr.wandMs())
        val gespeichert = u.ablage.schreiben(alle.mit(waechter, b.grundlinie)).isSuccess
        if (b.ersterLauf) {
            u.zustand(waechter, "Grundlinie gesetzt: ${lage.abos.size} Abo(s), Slots ${slots(lage)}")
        }
        b.deaktiviert.sorted().forEach { s -> u.zustand(waechter, "SIM-Abo in Slot ${s + 1} deaktiviert") }
        b.meldungen.forEach { m ->
            u.ereignis(
                Ereignis(
                    Ereignisart.SIM_ABO_GEAENDERT,
                    u.uhr.wandMs(),
                    u.uhr.laufMs(),
                    waechter.titel,
                    mapOf(RICHTUNG to m.richtung, SLOT to (m.slot + 1).toString()),
                    m.stufe,
                ),
            )
        }
        if (!gespeichert) return u.ausfall(waechter, "Grundlinie nicht schreibbar")
        u.gesundheit.erfolg(waechter)
        return Laufbericht(waechter, "${lage.abos.size} Abo(s), gemeldet ${b.meldungen.size}", b.meldungen.size)
    }

    private fun slots(lage: Simabolage): String =
        lage.abos.sortedBy { it.slot }.joinToString { "${it.slot + 1}" }.ifEmpty { "–" }
}

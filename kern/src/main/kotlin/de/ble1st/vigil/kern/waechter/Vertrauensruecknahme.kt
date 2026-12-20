package de.ble1st.vigil.kern.waechter

import de.ble1st.vigil.kern.auswertung.Netzverkehrstand

object Vertrauensruecknahme {
    fun wlan(g: Grundlinie, schluessel: String): Grundlinie? {
        val vertrauen = WlanWaechter.VERTRAUT + schluessel
        if (vertrauen !in g.namen) return null
        val geaendert = mutableSetOf<String>()
        val namen = g.namen.mapValues { (key, text) ->
            val sitzung = if (key.startsWith(WlanWaechter.OFFEN)) Wlansitzung.lesen(text) else null
            if (sitzung?.vertrauensschluessel == schluessel) {
                geaendert += key
                sitzung.copy(stufe = null, grund = null).text
            } else {
                text
            }
        } - vertrauen
        return g.copy(
            bekannt = namen.keys.toSortedSet(),
            gemeldet = g.gemeldet - geaendert,
            namen = namen,
        )
    }

    fun display(g: Grundlinie, schluessel: String): Grundlinie? {
        val vertrauen = UebertragungWaechter.VERTRAUT + schluessel
        if (vertrauen !in g.namen) return null
        val offen = UebertragungWaechter.OFFEN + schluessel
        val sitzung = g.namen[offen]?.let(Zielsitzung::lesen)
        val namen = if (sitzung == null) {
            g.namen - vertrauen
        } else {
            g.namen + (offen to sitzung.copy(stufe = null, grund = null).text) - vertrauen
        }
        return g.copy(
            bekannt = namen.keys.toSortedSet(),
            gemeldet = if (sitzung == null) g.gemeldet else g.gemeldet - offen,
            namen = namen,
        )
    }

    fun werkzeug(g: Grundlinie, schluessel: String): Grundlinie? {
        val merkmal = g.namen[schluessel]?.let(Eingriffsmerkmal::lesen)
        if (merkmal == null || merkmal.vertraut.isEmpty()) return null
        val neu = merkmal.copy(bekannt = emptySet(), vertraut = emptySet(), bindung = null)
        return g.copy(
            gemeldet = g.gemeldet - schluessel,
            namen = g.namen + (schluessel to neu.text),
        )
    }

    fun netz(stand: Netzverkehrstand, paket: String): Netzverkehrstand? {
        val app = stand.apps[paket]
        if (app == null || app.vertraut.isEmpty()) return null
        val neu = app.copy(
            meldungen = app.meldungen - app.vertraut,
            vertraut = emptySet(),
            bindung = null,
            umgehung = app.umgehung.mapValues { it.value.copy(gemeldet = false) },
        )
        return stand.copy(apps = stand.apps + (paket to neu))
    }
}

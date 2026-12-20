package de.ble1st.vigil.ui.suche

import android.content.Context
import de.ble1st.vigil.kern.katalog.Katalog
import de.ble1st.vigil.kern.modell.KatalogId
import de.ble1st.vigil.kern.protokoll.Kettenzeile
import de.ble1st.vigil.kern.waechter.Waechter
import de.ble1st.vigil.ui.R
import de.ble1st.vigil.ui.gemeinsam.Kernaltform
import de.ble1st.vigil.ui.gemeinsam.Kerntexte
import de.ble1st.vigil.ui.gemeinsam.Kernuebersetzung
import de.ble1st.vigil.ui.navigation.Seite
import de.ble1st.vigil.ui.protokoll.ProtokollZustand
import de.ble1st.vigil.ui.schutz.Appslage
import de.ble1st.vigil.ui.schutz.Richtlinientexte

object GlobaleSucheIndex {
    const val GERAET_PRUEFEN = "GeraetPruefen"
    const val LEIHNUTZER = "Leihnutzer"
    const val NETZVERKEHR = "NetzverkehrRoute"
    const val ENTSPERRCHRONIK = "EntsperrchronikRoute"

    private val OHNE_EIGENEN_TREFFER = setOf(
        Seite.SUCHE,
        Seite.VORSCHAU,
        Seite.RICHTLINIE,
        Seite.WAECHTER_DETAIL,
        Seite.NACHWEIS,
    )

    fun bauen(kontext: Context): List<GlobalerEintrag> {
        val seiten = Seite.entries.filterNot { it in OHNE_EIGENEN_TREFFER }.map { seite ->
            GlobalerEintrag(
                GlobaleKategorie.SEITEN,
                seite.name,
                kontext.getString(seite.titel),
                kontext.getString(seite.zweck),
                listOf(seite.name),
            )
        }
        val zusatz = listOf(
            GlobalerEintrag(
                GlobaleKategorie.SEITEN,
                GERAET_PRUEFEN,
                kontext.getString(R.string.seite_geraet_pruefen),
                stichwoerter = listOf(GERAET_PRUEFEN, "checkliste", "checklist"),
            ),
            GlobalerEintrag(
                GlobaleKategorie.SEITEN,
                LEIHNUTZER,
                kontext.getString(R.string.seite_leihnutzer),
                stichwoerter = listOf(LEIHNUTZER, "gast", "guest"),
            ),
            GlobalerEintrag(
                GlobaleKategorie.SEITEN,
                NETZVERKEHR,
                kontext.getString(R.string.seite_netzverkehr),
                stichwoerter = listOf(NETZVERKEHR, "domains", "netzprotokoll"),
            ),
            GlobalerEintrag(
                GlobaleKategorie.SEITEN,
                ENTSPERRCHRONIK,
                kontext.getString(R.string.seite_entsperrchronik),
                stichwoerter = listOf(ENTSPERRCHRONIK, "entsperrung", "unlock"),
            ),
        )
        val richtlinien = Suchindex.bauen(kontext).eintraege.map { eintrag ->
            GlobalerEintrag(
                GlobaleKategorie.RICHTLINIEN,
                eintrag.id.wert,
                eintrag.titel,
                eintrag.beschreibung,
                eintrag.stichwoerter + listOf(eintrag.api, eintrag.gruppe, eintrag.id.wert),
            )
        }
        val waechter = Waechter.entries.map { waechter ->
            GlobalerEintrag(
                GlobaleKategorie.WAECHTER,
                waechter.name,
                kontext.getString(Kerntexte.waechter(waechter)),
                waechter.titel,
                listOf(waechter.name, waechter.titel),
            )
        }
        return seiten + zusatz + richtlinien + waechter
    }

    fun apps(kontext: Context, lage: Appslage): List<GlobalerEintrag> = lage.apps.map { app ->
        val befunde = app.befunde.map { kontext.getString(Kerntexte.appbefund(it)) }
        GlobalerEintrag(
            GlobaleKategorie.APPS,
            app.paket,
            app.name,
            app.paket,
            befunde + listOf(app.paket, app.installer.orEmpty()),
        )
    }

    @Suppress("SpreadOperator")
    fun protokoll(kontext: Context, zeilen: List<Kettenzeile>): List<GlobalerEintrag> {
        val deutsch = kontext.getString(R.string.ue_sprache) == "de"
        val kern: (String) -> String = { roh ->
            if (deutsch) {
                Kernaltform.umschreiben(roh)
            } else {
                Kernuebersetzung.uebersetzen(
                    roh,
                    holen = { res: Int, argumente: Array<String> ->
                        kontext.resources.getString(res, *argumente)
                    },
                )
            }
        }
        val name: (String) -> String = { id ->
            runCatching { KatalogId(id) }.getOrNull()
                ?.let(Katalog::finde)
                ?.let { Richtlinientexte.zu(it.id) }
                ?.let { kontext.getString(it.name) }
                ?: id
        }
        return zeilen.map { zeile ->
            GlobalerEintrag(
                GlobaleKategorie.PROTOKOLL,
                zeile.n.toString(),
                "#${zeile.n} ${ProtokollZustand.kurz(zeile, name, kern)}",
                zeile.typ,
                listOf(zeile.n.toString(), zeile.inhalt),
            )
        }
    }
}

package de.ble1st.vigil.ui.suche

import androidx.annotation.StringRes
import de.ble1st.vigil.ui.R
import java.util.Locale

enum class GlobaleKategorie(@param:StringRes val titel: Int) {
    SEITEN(R.string.globale_kategorie_seiten),
    RICHTLINIEN(R.string.globale_kategorie_richtlinien),
    APPS(R.string.globale_kategorie_apps),
    WAECHTER(R.string.globale_kategorie_waechter),
    PROTOKOLL(R.string.globale_kategorie_protokoll),
}

data class GlobalerEintrag(
    val kategorie: GlobaleKategorie,
    val id: String,
    val titel: String,
    val beschreibung: String = "",
    val stichwoerter: List<String> = emptyList(),
)

data class GlobalerTreffer(val eintrag: GlobalerEintrag, val punkte: Int)

class GlobalerSuchindex(eintraege: List<GlobalerEintrag>) {
    private class Felder(
        val titel: List<String>,
        val kennung: List<String>,
        val stichwoerter: List<String>,
        val beschreibung: List<String>,
    )

    private class Zeile(
        val eintrag: GlobalerEintrag,
        val titel: String,
        val kennung: String,
        val felder: Felder,
    )

    private val zeilen = eintraege.map { eintrag ->
        Zeile(
            eintrag = eintrag,
            titel = Suchnormalisierung.normalisiere(eintrag.titel),
            kennung = Suchnormalisierung.normalisiere(eintrag.id),
            felder = Felder(
                titel = Suchnormalisierung.woerter(eintrag.titel),
                kennung = Suchnormalisierung.woerter(eintrag.id),
                stichwoerter = eintrag.stichwoerter.flatMap(Suchnormalisierung::woerter),
                beschreibung = Suchnormalisierung.woerter(eintrag.beschreibung),
            ),
        )
    }

    fun suche(
        anfrage: String,
        kategorien: Set<GlobaleKategorie> = emptySet(),
        limitJeKategorie: Int = LIMIT_JE_KATEGORIE,
    ): List<GlobalerTreffer> {
        val norm = Suchnormalisierung.normalisiere(anfrage)
        if (norm.length < Suchnormalisierung.MIN_ANFRAGE) return emptyList()
        val alleWoerter = norm.split(' ').filter { it.isNotEmpty() }
        val inhaltlich = alleWoerter.filterNot(Suchnormalisierung::istStoppwort)
        val woerter = inhaltlich.ifEmpty { alleWoerter }
        val treffer = zeilen.asSequence()
            .filter { kategorien.isEmpty() || it.eintrag.kategorie in kategorien }
            .mapNotNull { zeile -> bewerte(zeile, woerter) }
            .toList()
        return treffer.groupBy { it.eintrag.kategorie }
            .values
            .flatMap { gruppe -> sortiert(gruppe).take(limitJeKategorie) }
            .let(::sortiert)
    }

    private fun bewerte(zeile: Zeile, woerter: List<String>): GlobalerTreffer? {
        val begriff = woerter.joinToString(" ")
        var punkte = 0
        for (wort in woerter) {
            val beste = maxOf(
                passung(wort, zeile.felder.titel, TITEL_GEWICHT, true),
                passung(wort, zeile.felder.kennung, KENNUNG_GEWICHT, false),
                passung(wort, zeile.felder.stichwoerter, STICHWORT_GEWICHT, true),
                passung(wort, zeile.felder.beschreibung, BESCHREIBUNG_GEWICHT, false),
            )
            if (beste == 0) return null
            punkte += beste
        }
        if (zeile.titel == begriff || zeile.kennung == begriff) punkte += EXAKT_BONUS
        if (zeile.titel.startsWith(begriff)) punkte += ANFANG_BONUS
        punkte -= zeile.felder.titel.size
        return GlobalerTreffer(zeile.eintrag, punkte)
    }

    private fun passung(wort: String, feld: List<String>, gewicht: Int, unscharf: Boolean): Int {
        var beste = 0
        for (kandidat in feld) {
            val grund = when {
                kandidat == wort -> EXAKT
                wort.length >= PRAEFIX_AB && kandidat.startsWith(wort) -> PRAEFIX
                wort.length >= TEILSTRING_AB && kandidat.contains(wort) -> TEILSTRING
                unscharf && wort.length >= FUZZY_AB && fuzzy(wort, kandidat) -> FUZZY
                else -> 0
            }
            beste = maxOf(beste, grund * gewicht)
            if (grund == EXAKT) break
        }
        return beste
    }

    private fun fuzzy(a: String, b: String): Boolean =
        kotlin.math.abs(a.length - b.length) <= 1 && Suchnormalisierung.distanz(a, b) <= 1

    private fun sortiert(treffer: List<GlobalerTreffer>): List<GlobalerTreffer> = treffer.sortedWith(
        compareByDescending<GlobalerTreffer> { it.punkte }
            .thenBy { it.eintrag.kategorie.ordinal }
            .thenBy { it.eintrag.titel.lowercase(Locale.ROOT) }
            .thenBy { it.eintrag.id },
    )

    private companion object {
        const val LIMIT_JE_KATEGORIE = 20
        const val TITEL_GEWICHT = 10
        const val KENNUNG_GEWICHT = 8
        const val STICHWORT_GEWICHT = 7
        const val BESCHREIBUNG_GEWICHT = 3
        const val EXAKT = 10
        const val PRAEFIX = 8
        const val TEILSTRING = 5
        const val FUZZY = 3
        const val PRAEFIX_AB = 1
        const val TEILSTRING_AB = 3
        const val FUZZY_AB = 5
        const val EXAKT_BONUS = 200
        const val ANFANG_BONUS = 50
    }
}

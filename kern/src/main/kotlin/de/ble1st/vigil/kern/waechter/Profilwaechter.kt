package de.ble1st.vigil.kern.waechter

import de.ble1st.vigil.kern.ereignis.ANZAHL
import de.ble1st.vigil.kern.ereignis.BISHER
import de.ble1st.vigil.kern.ereignis.DETAIL
import de.ble1st.vigil.kern.ereignis.Ereignis
import de.ble1st.vigil.kern.ereignis.Ereignisart
import de.ble1st.vigil.kern.ereignis.KENNUNG
import de.ble1st.vigil.kern.ereignis.Meldestufe
import de.ble1st.vigil.kern.ereignis.RICHTUNG
import de.ble1st.vigil.kern.ereignis.TEXT

enum class ProfilSperre(val schluessel: String, val text: String) {
    NUTZER("no_add_user", "Zusätzliche Nutzer"),
    VERWALTET("no_add_managed_profile", "Verwaltete Profile"),
    KLON("no_add_clone_profile", "App-Klone"),
    PRIVAT("no_add_private_profile", "Privater Bereich"),
}

enum class ProfilAenderungsart(val schluessel: String) {
    PROFILE("profile_count"),
    NUTZER("user_count"),
    ZUSATZPROFIL("additional_profile"),
    VERWALTETES_PROFIL("managed_profile"),
    SPERRE("restriction"),
}

data class ProfilStand(
    val profile: Int,
    val nutzer: Int,
    val zusatzprofil: Boolean,
    val verwaltetesProfil: Boolean,
    val sperren: Set<ProfilSperre>,
) {
    internal fun merkmal(): Map<String, String> = buildMap {
        put(PROFILE, profile.toString())
        put(USER, nutzer.toString())
        put(ADDITIONAL, zusatzprofil.toString())
        put(MANAGED, verwaltetesProfil.toString())
        ProfilSperre.entries.forEach { put(schluessel(it), (it in sperren).toString()) }
    }

    companion object {
        private const val PROFILE = "profile"
        private const val USER = "users"
        private const val ADDITIONAL = "additional"
        private const val MANAGED = "managed"
        private const val SPERRE = "restriction:"

        private fun schluessel(s: ProfilSperre): String = SPERRE + s.schluessel

        fun aus(g: Grundlinie): ProfilStand? {
            val n = g.namen
            val profile = n[PROFILE]?.toIntOrNull()?.takeIf { it >= 0 }
            val nutzer = n[USER]?.toIntOrNull()?.takeIf { it >= 0 }
            val zusatzprofil = n[ADDITIONAL]?.zuBoolean()
            val verwaltetesProfil = n[MANAGED]?.zuBoolean()
            val sperren = ProfilSperre.entries.associateWith { n[schluessel(it)]?.zuBoolean() }
            val fehlend = listOf(profile, nutzer, zusatzprofil, verwaltetesProfil).any { it == null } ||
                sperren.any { it.value == null }
            if (fehlend) return null
            return ProfilStand(
                checkNotNull(profile),
                checkNotNull(nutzer),
                checkNotNull(zusatzprofil),
                checkNotNull(verwaltetesProfil),
                ProfilSperre.entries.filterTo(sortedSetOf()) { sperren[it] == true },
            )
        }

        private fun String.zuBoolean(): Boolean? = when (this) {
            "true" -> true
            "false" -> false
            else -> null
        }
    }
}

data class ProfilAenderung(
    val art: ProfilAenderungsart,
    val richtung: String,
    val stufe: Meldestufe,
    val werte: Pair<Int, Int>? = null,
    val sperre: ProfilSperre? = null,
)

data class ProfilBefund(
    val grundlinie: Grundlinie,
    val aenderungen: List<ProfilAenderung>,
    val reparieren: Boolean,
)

object ProfilBewerter {
    fun bewerten(alt: ProfilStand?, ist: ProfilStand, addUserImSoll: Boolean, wandMs: Long): ProfilBefund {
        val aenderungen = if (alt == null) {
            emptyList()
        } else {
            buildList {
                entfernt(ProfilAenderungsart.PROFILE, alt.profile, ist.profile)?.let(::add)
                entfernt(ProfilAenderungsart.NUTZER, alt.nutzer, ist.nutzer)?.let(::add)
                modus(ProfilAenderungsart.ZUSATZPROFIL, alt.zusatzprofil, ist.zusatzprofil)?.let(::add)
                modus(ProfilAenderungsart.VERWALTETES_PROFIL, alt.verwaltetesProfil, ist.verwaltetesProfil)?.let(::add)
                if (addUserImSoll) {
                    (alt.sperren - ist.sperren).forEach { s ->
                        add(ProfilAenderung(ProfilAenderungsart.SPERRE, WEG, Meldestufe.WARNUNG, sperre = s))
                    }
                }
            }
        }
        val merker = ist.merkmal()
        val grundlinie = Grundlinie(
            bekannt = merker.keys,
            namen = merker,
            gesetztWandMs = wandMs,
        )
        return ProfilBefund(grundlinie, aenderungen, aenderungen.any { it.art == ProfilAenderungsart.SPERRE })
    }

    private fun entfernt(art: ProfilAenderungsart, alt: Int, neu: Int): ProfilAenderung? {
        if (neu >= alt) return null
        return ProfilAenderung(art, WEG, Meldestufe.HINWEIS, alt to neu)
    }

    private fun modus(art: ProfilAenderungsart, alt: Boolean, neu: Boolean): ProfilAenderung? {
        if (alt == neu) return null
        return ProfilAenderung(
            art,
            if (neu) HINZU else WEG,
            if (neu) Meldestufe.WARNUNG else Meldestufe.HINWEIS,
        )
    }

    const val HINZU = "hinzu"
    const val WEG = "weg"
}

object ProfilMeldung {
    fun text(a: ProfilAenderung): String = when (a.art) {
        ProfilAenderungsart.PROFILE -> "Sichtbare Profile: ${a.werte?.first} → ${a.werte?.second}"
        ProfilAenderungsart.NUTZER -> "Nutzerkonten: ${a.werte?.first} → ${a.werte?.second}"
        ProfilAenderungsart.ZUSATZPROFIL -> if (a.richtung == ProfilBewerter.HINZU) {
            "Vigil läuft jetzt in einem Zusatzprofil"
        } else {
            "Vigil läuft nicht mehr in einem Zusatzprofil"
        }
        ProfilAenderungsart.VERWALTETES_PROFIL -> if (a.richtung == ProfilBewerter.HINZU) {
            "Vigil läuft jetzt in einem verwalteten Profil"
        } else {
            "Vigil läuft nicht mehr in einem verwalteten Profil"
        }
        ProfilAenderungsart.SPERRE -> "Profilsperre fehlt: ${checkNotNull(a.sperre).text}"
    }

    fun nutzlast(a: ProfilAenderung): Map<String, String> = buildMap {
        put(KENNUNG, a.art.schluessel + (a.sperre?.let { ":${it.schluessel}" }.orEmpty()))
        put(RICHTUNG, a.richtung)
        put(TEXT, text(a))
        a.werte?.let {
            put(BISHER, it.first.toString())
            put(ANZAHL, it.second.toString())
        }
        a.sperre?.let { put(DETAIL, it.schluessel) }
    }

    fun zustand(s: ProfilStand): String =
        "Profile: ${s.profile}; Nutzer: ${s.nutzer}; Zusatzprofil: ${s.zusatzprofil.jaNein()}; " +
            "verwaltetes Profil: ${s.verwaltetesProfil.jaNein()}; Profilsperren: ${s.sperren.size} " +
            "von ${ProfilSperre.entries.size}"

    private fun Boolean.jaNein(): String = if (this) "ja" else "nein"
}

class ProfilWaechter(
    private val leser: WaechterLeser<ProfilStand>,
    private val u: Waechterumgebung,
    private val addUserImSoll: () -> Boolean,
    private val abgleich: () -> Unit,
) : Waechterlauf {
    override val waechter: Waechter = Waechter.PROFILE

    override fun laufen(): Laufbericht {
        val ist = runCatching { leser.lesen() }.getOrNull()
        val alle = runCatching { u.ablage.lesen() }.getOrNull()
        val gespeichert = alle?.von(waechter)
        val alt = gespeichert?.let(ProfilStand::aus)
        val soll = runCatching(addUserImSoll).getOrNull()
        val fehler = when {
            ist == null -> "Profile nicht lesbar"
            alle == null -> "Grundlinie nicht lesbar"
            gespeichert != null && alt == null -> "Profil-Grundlinie nicht lesbar"
            soll == null -> "Soll nicht lesbar"
            else -> null
        }
        if (fehler != null) return u.ausfall(waechter, fehler)
        return bewerten(checkNotNull(ist), checkNotNull(alle), alt, checkNotNull(soll))
    }

    private fun bewerten(ist: ProfilStand, alle: Grundlinien, alt: ProfilStand?, soll: Boolean): Laufbericht {
        val b = ProfilBewerter.bewerten(alt, ist, soll, u.uhr.wandMs())
        if (b.reparieren) runCatching(abgleich)
        val ereignisse = b.aenderungen.map { a ->
            val e = Ereignis(
                Ereignisart.PROFIL_GEAENDERT,
                u.uhr.wandMs(),
                u.uhr.laufMs(),
                waechter.titel,
                ProfilMeldung.nutzlast(a),
                a.stufe,
            )
            e to u.durch(e)
        }
        val grundlinie = b.grundlinie.copy(
            gesetztWandMs = alle.von(waechter)?.gesetztWandMs ?: b.grundlinie.gesetztWandMs,
        )
        if (ereignisse.all { it.second } && u.ablage.schreiben(alle.mit(waechter, grundlinie)).isFailure) {
            return u.ausfall(waechter, "Grundlinie nicht schreibbar")
        }
        if (alt == null || alt != ist) {
            val text = ProfilMeldung.zustand(ist)
            u.zustand(waechter, if (alt == null) "Grundlinie gesetzt: $text" else text)
        }
        u.gesundheit.erfolg(waechter)
        return Laufbericht(waechter, ProfilMeldung.zustand(ist), ereignisse.count { it.second })
    }
}

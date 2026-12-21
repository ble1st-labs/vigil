package de.ble1st.vigil.kern.verschaerfung

import de.ble1st.vigil.kern.aenderung.Ergebnis
import de.ble1st.vigil.kern.modell.Auftrag
import de.ble1st.vigil.kern.modell.Einstellwerte
import de.ble1st.vigil.kern.modell.Freigabe
import de.ble1st.vigil.kern.modell.Herkunft
import de.ble1st.vigil.kern.modell.Stufe
import de.ble1st.vigil.kern.ports.FaktenQuelle
import de.ble1st.vigil.kern.ports.SollSpeicher
import de.ble1st.vigil.kern.ports.Uhr
import de.ble1st.vigil.kern.profil.Profile
import java.time.Instant
import java.time.ZoneId

data class Verschaerfungsstand(val letzterTag: Long? = null)

interface Verschaerfungsablage {
    fun lesen(): Result<Verschaerfungsstand>

    fun schreiben(stand: Verschaerfungsstand): Result<Unit>
}

data class Verschaerfungstermin(val wandMs: Long, val tag: Long)

object Verschaerfungszeit {
    private const val MINUTEN_PRO_STUNDE = 60

    fun heute(minute: Int, jetztMs: Long, zone: ZoneId): Verschaerfungstermin? {
        require(minute in Einstellwerte.NEUSTART_MINUTEN)
        val jetzt = Instant.ofEpochMilli(jetztMs).atZone(zone)
        val termin = jetzt.toLocalDate().atTime(minute / MINUTEN_PRO_STUNDE, minute % MINUTEN_PRO_STUNDE).atZone(zone)
        return if (termin.toInstant().toEpochMilli() <= jetztMs) {
            Verschaerfungstermin(termin.toInstant().toEpochMilli(), jetzt.toLocalDate().toEpochDay())
        } else {
            null
        }
    }

    fun naechster(minute: Int, jetztMs: Long, zone: ZoneId): Verschaerfungstermin {
        require(minute in Einstellwerte.NEUSTART_MINUTEN)
        val jetzt = Instant.ofEpochMilli(jetztMs).atZone(zone)
        var datum = jetzt.toLocalDate()
        var termin = datum.atTime(minute / MINUTEN_PRO_STUNDE, minute % MINUTEN_PRO_STUNDE).atZone(zone)
        if (termin.toInstant().toEpochMilli() <= jetztMs) {
            datum = datum.plusDays(1)
            termin = datum.atTime(minute / MINUTEN_PRO_STUNDE, minute % MINUTEN_PRO_STUNDE).atZone(zone)
        }
        return Verschaerfungstermin(termin.toInstant().toEpochMilli(), datum.toEpochDay())
    }
}

class Verschaerfungsumgebung(
    val soll: SollSpeicher,
    val werte: () -> Einstellwerte,
    val ablage: Verschaerfungsablage,
    val uhr: Uhr,
    val fakten: FaktenQuelle,
    val zone: () -> ZoneId = { ZoneId.systemDefault() },
)

class Verschaerfungslauf(
    private val u: Verschaerfungsumgebung,
    private val ausfuehren: (Auftrag, Freigabe, FaktenQuelle) -> Ergebnis,
) {
    fun laufen(): String = runCatching { pruefen() }.getOrElse {
        "Zeitverschärfung: Ausfall (${it.javaClass.simpleName})"
    }

    fun naechsterTerminMs(): Long? = runCatching {
        val minute = u.werte().verschaerfungMinute ?: return@runCatching null
        val termin = Verschaerfungszeit.naechster(minute, u.uhr.wandMs(), u.zone())
        (termin.wandMs - u.uhr.wandMs()).coerceAtLeast(0L)
    }.getOrNull()

    private fun pruefen(): String {
        val minute = u.werte().verschaerfungMinute ?: return "Zeitverschärfung: aus"
        val termin = Verschaerfungszeit.heute(minute, u.uhr.wandMs(), u.zone())
        return termin?.let(::ausfuehren) ?: "Zeitverschärfung: noch nicht fällig"
    }

    private fun ausfuehren(termin: Verschaerfungstermin): String {
        val stand = u.ablage.lesen().getOrThrow()
        if (stand.letzterTag == termin.tag) return "Zeitverschärfung: heute bereits ausgeführt"
        return festungAusfuehren(termin, stand)
    }

    private fun festungAusfuehren(termin: Verschaerfungstermin, stand: Verschaerfungsstand): String {
        val alt = u.soll.lesen()
        val ziel = Profile.stufenwechsel(alt.wahl, Stufe.FESTUNG)
        val ergebnis = ausfuehren(Auftrag.Wahl(ziel, Herkunft.REAKTION), Freigabe.KEINE, u.fakten)
        if (ergebnis !is Ergebnis.Ausgefuehrt || ergebnis.abbruch != null) {
            return "Zeitverschärfung: nicht vollständig, bleibt offen"
        }
        u.ablage.schreiben(stand.copy(letzterTag = termin.tag)).getOrThrow()
        return if (ergebnis.schritte.isEmpty()) {
            "Zeitverschärfung: Festung war bereits gewählt"
        } else {
            "Zeitverschärfung: Festung ausgeführt"
        }
    }
}

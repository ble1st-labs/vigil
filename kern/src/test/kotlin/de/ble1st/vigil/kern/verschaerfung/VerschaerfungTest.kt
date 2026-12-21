package de.ble1st.vigil.kern.verschaerfung

import de.ble1st.vigil.kern.aenderung.PfadWelt
import de.ble1st.vigil.kern.modell.Einstellwerte
import de.ble1st.vigil.kern.modell.Herkunft
import de.ble1st.vigil.kern.modell.KatalogId
import de.ble1st.vigil.kern.modell.Soll
import de.ble1st.vigil.kern.modell.Stufe
import de.ble1st.vigil.kern.ports.FaktenQuelle
import de.ble1st.vigil.kern.profil.Profile
import de.ble1st.vigil.testing.Beispiele
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

private class FakeVerschaerfungsablage : Verschaerfungsablage {
    var stand = Verschaerfungsstand()
    var lesenScheitert = false
    var schreibenScheitert = false

    override fun lesen(): Result<Verschaerfungsstand> =
        if (lesenScheitert) Result.failure(IllegalStateException("unlesbar")) else Result.success(stand)

    override fun schreiben(stand: Verschaerfungsstand): Result<Unit> {
        if (schreibenScheitert) return Result.failure(IllegalStateException("nicht schreibbar"))
        this.stand = stand
        return Result.success(Unit)
    }
}

private class Verschaerfungswelt(
    minute: Int? = 12 * 60,
    soll: Soll = Soll.LEER,
    geraetAn: Set<KatalogId> = emptySet(),
    private val zone: ZoneId = ZoneOffset.UTC,
) {
    val welt = PfadWelt(soll, geraetAn)
    val ablage = FakeVerschaerfungsablage()
    var werte = Einstellwerte(verschaerfungMinute = minute)
    private val fakten = FaktenQuelle { Beispiele.fakten(katalogAktiv = welt.speicher.soll.ids) }
    val lauf = Verschaerfungslauf(
        Verschaerfungsumgebung(welt.speicher, { werte }, ablage, welt.uhr, fakten) { zone },
        welt.pfad::ausfuehren,
    )

    fun zeit(stunde: Int, minute: Int) {
        welt.uhr.wand = LocalDateTime.of(2027, 1, 15, stunde, minute).toInstant(ZoneOffset.UTC).toEpochMilli()
    }
}

class VerschaerfungTest {
    @Test
    fun `Tagestermin und naechster Termin beachten die lokale Tagesgrenze`() {
        val zone = ZoneId.of("Europe/Berlin")
        val vor = LocalDateTime.of(2027, 1, 15, 11, 59).atZone(zone).toInstant().toEpochMilli()
        val genau = LocalDateTime.of(2027, 1, 15, 12, 0).atZone(zone).toInstant().toEpochMilli()
        val nach = LocalDateTime.of(2027, 1, 15, 12, 1).atZone(zone).toInstant().toEpochMilli()
        assertNull(Verschaerfungszeit.heute(720, vor, zone))
        assertEquals(720, Verschaerfungszeit.heute(720, genau, zone)?.wandMs?.let {
            LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), zone).hour * 60 +
                LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), zone).minute
        })
        assertEquals(Verschaerfungszeit.heute(720, genau, zone), Verschaerfungszeit.heute(720, nach, zone))
        assertEquals(genau, Verschaerfungszeit.naechster(720, vor, zone).wandMs)
        val morgen = LocalDateTime.of(2027, 1, 16, 12, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(morgen, Verschaerfungszeit.naechster(720, genau, zone).wandMs)
        assertEquals(morgen, Verschaerfungszeit.naechster(720, nach, zone).wandMs)
    }

    @Test
    fun `Sommerzeitwechsel verwendet die Zonenregeln und nicht eine feste 24-Stunden-Dauer`() {
        val zone = ZoneId.of("America/New_York")
        val jetzt = LocalDateTime.of(2027, 3, 14, 1, 30).atZone(zone).toInstant().toEpochMilli()
        val termin = Verschaerfungszeit.naechster(120, jetzt, zone)
        val lokal = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(termin.wandMs), zone)
        assertEquals(LocalDateTime.of(2027, 3, 14, 3, 0), lokal)
        assertEquals(java.time.LocalDate.of(2027, 3, 14).toEpochDay(), termin.tag)
    }

    @Test
    fun `vor der Zeit und bei abgeschalteter Automatik geschieht nichts`() {
        val w = Verschaerfungswelt()
        w.zeit(11, 59)
        assertEquals("Zeitverschärfung: noch nicht fällig", w.lauf.laufen())
        assertEquals(Soll.LEER, w.welt.speicher.soll)
        assertTrue(w.lauf.naechsterTerminMs() == 60_000L)
        w.werte = Einstellwerte()
        assertNull(w.lauf.naechsterTerminMs())
        assertEquals("Zeitverschärfung: aus", w.lauf.laufen())
    }

    @Test
    fun `faellige Verschärfung waehlt Festung ueber den Pruefpfad und nur einmal pro Tag`() {
        val w = Verschaerfungswelt()
        w.zeit(12, 0)
        assertEquals("Zeitverschärfung: Festung ausgeführt", w.lauf.laufen())
        assertEquals(Stufe.FESTUNG, w.welt.speicher.soll.wahl.stufe)
        assertEquals(java.time.LocalDate.of(2027, 1, 15).toEpochDay(), w.ablage.stand.letzterTag)
        assertTrue(w.welt.protokoll.zeilen.any { it.herkunft == Herkunft.REAKTION })
        val schritte = w.welt.geraet.aufrufe.size
        assertEquals("Zeitverschärfung: heute bereits ausgeführt", w.lauf.laufen())
        assertEquals(schritte, w.welt.geraet.aufrufe.size)
        w.zeit(23, 59)
        assertEquals("Zeitverschärfung: heute bereits ausgeführt", w.lauf.laufen())
    }

    @Test
    fun `bereits gewaehlte Festung wird als erledigt markiert ohne weiteren Geraetezugriff`() {
        val wahl = Profile.stufenwechsel(Soll.LEER.wahl, Stufe.FESTUNG)
        val soll = Soll(wahl, Profile.wirksam(wahl, Beispiele.fakten()))
        val w = Verschaerfungswelt(soll = soll, geraetAn = soll.ids)
        w.zeit(13, 0)
        assertEquals("Zeitverschärfung: Festung war bereits gewählt", w.lauf.laufen())
        assertTrue(w.welt.geraet.aufrufe.isEmpty())
        assertEquals(java.time.LocalDate.of(2027, 1, 15).toEpochDay(), w.ablage.stand.letzterTag)
    }

    @Test
    fun `Teilabbruch bleibt offen und wird beim naechsten Anstoss wiederholt`() {
        val w = Verschaerfungswelt()
        w.zeit(12, 30)
        val ziel = Profile.stufenwechsel(w.welt.speicher.soll.wahl, Stufe.FESTUNG)
        val id = Profile.wirksam(ziel, Beispiele.fakten()).first()
        w.welt.geraet.schlaegtFehl += id
        assertEquals("Zeitverschärfung: nicht vollständig, bleibt offen", w.lauf.laufen())
        assertNull(w.ablage.stand.letzterTag)
        w.welt.geraet.schlaegtFehl -= id
        assertEquals("Zeitverschärfung: Festung ausgeführt", w.lauf.laufen())
        assertEquals(Stufe.FESTUNG, w.welt.speicher.soll.wahl.stufe)
        assertEquals(java.time.LocalDate.of(2027, 1, 15).toEpochDay(), w.ablage.stand.letzterTag)
    }

    @Test
    fun `unlesbare Ablage verhindert die Ausfuehrung`() {
        val w = Verschaerfungswelt()
        w.zeit(12, 0)
        w.ablage.lesenScheitert = true
        assertEquals("Zeitverschärfung: Ausfall (IllegalStateException)", w.lauf.laufen())
        assertEquals(Soll.LEER, w.welt.speicher.soll)
        assertTrue(w.welt.geraet.aufrufe.isEmpty())
    }
}

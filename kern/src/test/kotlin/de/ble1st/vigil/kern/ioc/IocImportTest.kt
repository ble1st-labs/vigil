package de.ble1st.vigil.kern.ioc

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.security.MessageDigest
import java.util.Base64

class IocImportTest {
    private class Ablage(var stand: IocBestand = Ausgang.konfiguriert()) : IocAblage {
        var schreibenErlaubt = true

        override fun lesen(): IocBestand = stand

        override fun schreiben(bestand: IocBestand): Result<Unit> {
            if (!schreibenErlaubt) return Result.failure(IllegalStateException("voll"))
            stand = bestand
            return Result.success(Unit)
        }
    }

    private val ablage = Ablage()
    private var jetzt = 1_000L
    private val import = IocImport(ablage, IocSignaturpruefer { _, daten, signatur ->
        signatur.contentEquals(hash(daten))
    }, { jetzt })

    @Test
    fun `gueltige Datei wird importiert und alte Serien bleiben abgelehnt`() {
        val erste = datei(serie = 1L)
        val pruefung = import.uebernehmen(IocFormat.text(erste), "abc")
        assertTrue(pruefung.erlaubt, "$pruefung")
        assertEquals(1L, ablage.stand.serie)
        assertEquals(erste.indikatoren, ablage.stand.aktiveIndikatoren(jetzt))
        assertEquals("abc", ablage.stand.dateiSha256)

        assertEquals(IocFehler.SERIE_NICHT_NEUER, import.pruefen(IocFormat.text(erste), "abc").fehler)
        assertEquals(IocFehler.FORMAT, import.pruefen(IocFormat.text(datei(serie = 0L)), "abc").fehler)
        assertEquals(1L, ablage.stand.serie)
    }

    @Test
    fun `manipulierte Nutzlast und falsches Format werden nicht uebernommen`() {
        val original = datei(serie = 1L)
        val manipuliert = original.copy(
            indikatoren = listOf(IocEintrag(IocArt.PAKET, "org.evil")),
        )
        assertEquals(
            IocFehler.SIGNATUR_UNGUELTIG,
            import.pruefen(IocFormat.text(manipuliert), "abc").fehler,
        )
        assertEquals(IocFehler.FORMAT, import.pruefen(IocFormat.text(original.copy(format = "fremd")), "abc").fehler)
        assertEquals(IocFehler.FORMAT, import.pruefen("{".toByteArray(), "abc").fehler)
        assertEquals(0L, ablage.stand.serie)
    }

    @Test
    fun `ohne hinterlegten Schluessel ist kein Import pruefbar`() {
        ablage.stand = IocBestand()
        assertEquals(IocFehler.KEIN_SCHLUESSEL, import.pruefen(IocFormat.text(datei()), "abc").fehler)
        assertFalse(ablage.stand.konfiguriert)
    }

    @Test
    fun `Ablauf und ungueltige oder doppelte Indikatoren sperren den Import`() {
        assertEquals(IocFehler.ABGELAUFEN, import.pruefen(IocFormat.text(datei(gueltigBis = jetzt)), "abc").fehler)
        val ungueltig = datei(indikatoren = listOf(IocEintrag(IocArt.PAKET, "kein paket")))
        assertEquals(IocFehler.INDIKATOR_UNGUELTIG, import.pruefen(IocFormat.text(ungueltig), "abc").fehler)
        val doppelt = datei(indikatoren = listOf(
            IocEintrag(IocArt.SIGNATUR_SHA256, "AA".repeat(32)),
            IocEintrag(IocArt.SIGNATUR_SHA256, "aa".repeat(32)),
        ))
        assertEquals(IocFehler.INDIKATOR_UNGUELTIG, import.pruefen(IocFormat.text(doppelt), "abc").fehler)
    }

    @Test
    fun `neue leere Liste entfernt alte Indikatoren und Schluesselwechsel setzt die Serie zurueck`() {
        import.uebernehmen(IocFormat.text(datei(serie = 4L)), "alt").also { assertTrue(it.erlaubt) }
        val leer = datei(serie = 5L, indikatoren = emptyList())
        assertTrue(import.uebernehmen(IocFormat.text(leer), "neu").erlaubt)
        assertTrue(ablage.stand.indikatoren.isEmpty())
        assertEquals(5L, ablage.stand.serie)

        val schluessel = Base64.getDecoder().decode(ablage.stand.oeffentlicherSchluessel)
        assertNull(import.vertrauen(schluessel))
        assertEquals(0L, ablage.stand.serie)
        assertTrue(ablage.stand.indikatoren.isEmpty())
        assertEquals(IocFormat.fingerabdruck(schluessel), ablage.stand.schluesselSha256)
    }

    @Test
    fun `Schreibfehler wird gemeldet und zu große Dateien werden vor dem Parsen abgelehnt`() {
        ablage.schreibenErlaubt = false
        assertEquals(
            IocFehler.SCHREIBEN,
            import.uebernehmen(IocFormat.text(datei()), "abc").fehler,
        )
        assertEquals(
            IocFehler.DATEI_ZU_GROSS,
            import.pruefen(ByteArray(IocFormat.MAX_BYTES.toInt() + 1), "abc").fehler,
        )
    }

    private fun datei(
        serie: Long = 1L,
        gueltigBis: Long = 2_000L,
        indikatoren: List<IocEintrag> = listOf(IocEintrag(IocArt.PAKET, "org.example.app", "Test")),
    ): IocDatei {
        val nutzlast = IocNutzlast(IocFormat.FORMAT, serie, gueltigBis, indikatoren)
        val signatur = Base64.getEncoder().encodeToString(hash(IocFormat.signaturEingabe(nutzlast)))
        return IocFormat.datei(nutzlast, signatur)
    }

    private companion object {
        fun hash(daten: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(daten)
    }
}

private object Ausgang {
    fun konfiguriert() = IocBestand(
        schluesselSha256 = "ab",
        oeffentlicherSchluessel = Base64.getEncoder().encodeToString("testschluessel".toByteArray()),
    )
}

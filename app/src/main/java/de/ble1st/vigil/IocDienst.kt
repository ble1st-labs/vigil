package de.ble1st.vigil

import de.ble1st.vigil.daten.ioc.IocSchluessel
import de.ble1st.vigil.daten.ioc.JcaIocSignaturpruefer
import de.ble1st.vigil.kern.ioc.IocFehler
import de.ble1st.vigil.kern.ioc.IocFormat
import de.ble1st.vigil.kern.ioc.IocImport
import de.ble1st.vigil.kern.ioc.IocPruefung
import de.ble1st.vigil.kern.sicherheit.Pinantwort
import de.ble1st.vigil.ui.einstellungen.IocAktion
import de.ble1st.vigil.ui.einstellungen.IocBild

class IocDienst(
    private val d: Dienste,
    private val mitPin: (CharArray, () -> Unit) -> Pinantwort = d.nachweis::mitPin,
) {
    private val import = IocImport(d.daten.ioc, JcaIocSignaturpruefer(), d.uhr::wandMs)
    private var kandidat: Kandidat? = null
    private var letztePruefung: IocPruefung? = null
    private var letzteAktion: IocAktion? = null

    private class Kandidat(val bytes: ByteArray, val sha256: String)

    fun bild(): IocBild = IocBild(import.bestand(), letztePruefung, letzteAktion)

    fun schluesselFingerabdruck(text: String): String? =
        IocSchluessel.oeffentlichDer(text)?.let(IocFormat::fingerabdruck)

    fun schluesselMitPin(pin: CharArray, text: String): Pinantwort = mitPin(pin) {
        val schluessel = IocSchluessel.oeffentlichDer(text)
        if (schluessel == null) {
            letzteAktion = IocAktion.SCHLUESSEL_FEHLER
        } else {
            val fehler = import.vertrauen(schluessel)
            letzteAktion = if (fehler == null) IocAktion.SCHLUESSEL_GEWECHSELT else IocAktion.SCHLUESSEL_FEHLER
            if (fehler == null) {
                verwerfen()
                letzteAktion = IocAktion.SCHLUESSEL_GEWECHSELT
                d.nachweis.notieren("IOC-Signaturschlüssel mit PIN gewechselt")
            }
        }
    }

    internal fun pruefenDatei(eingang: Eingang?): IocPruefung {
        val bytes = runCatching {
            when {
                eingang == null -> null
                eingang.groesse > IocFormat.MAX_BYTES -> null
                else -> eingang.datei.readBytes()
            }
        }.getOrNull()
        runCatching { eingang?.datei?.delete() }
        val pruefung = when {
            eingang == null -> IocPruefung(IocFehler.DATEI_LESEN)
            eingang.groesse > IocFormat.MAX_BYTES -> IocPruefung(
                IocFehler.DATEI_ZU_GROSS,
                dateiSha256 = eingang.sha256,
            )
            bytes == null -> IocPruefung(IocFehler.DATEI_LESEN, dateiSha256 = eingang.sha256)
            else -> import.pruefen(bytes, eingang.sha256)
        }
        kandidat?.bytes?.fill(0)
        kandidat = if (pruefung.erlaubt && bytes != null && eingang != null) {
            Kandidat(bytes, eingang.sha256)
        } else {
            null
        }
        letztePruefung = pruefung
        letzteAktion = null
        return pruefung
    }

    fun importierenMitPin(pin: CharArray): Pinantwort = mitPin(pin) {
        val aktuell = kandidat
        if (aktuell == null) {
            letzteAktion = IocAktion.IMPORT_FEHLER
        } else {
            val pruefung = import.uebernehmen(aktuell.bytes, aktuell.sha256)
            letztePruefung = if (pruefung.erlaubt) null else pruefung
            letzteAktion = if (pruefung.erlaubt) IocAktion.IMPORT_UEBERNOMMEN else IocAktion.IMPORT_FEHLER
            kandidat = null
            aktuell.bytes.fill(0)
            if (pruefung.erlaubt) {
                d.nachweis.notieren("Signierte IOC-Liste mit PIN importiert (Serie ${pruefung.datei?.serie})")
                d.gesamtlaufEinreihen("ioc-import")
            }
        }
    }

    fun verwerfen() {
        kandidat?.bytes?.fill(0)
        kandidat = null
        letztePruefung = null
        letzteAktion = null
    }
}

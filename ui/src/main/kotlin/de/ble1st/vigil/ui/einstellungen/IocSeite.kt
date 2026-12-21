@file:Suppress("MatchingDeclarationName")

package de.ble1st.vigil.ui.einstellungen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import de.ble1st.vigil.design.VigilAbstand
import de.ble1st.vigil.design.komponenten.ListenAbschnitt
import de.ble1st.vigil.design.komponenten.VigilSeite
import de.ble1st.vigil.kern.ioc.IocBestand
import de.ble1st.vigil.kern.ioc.IocFehler
import de.ble1st.vigil.kern.ioc.IocPruefung
import de.ble1st.vigil.kern.sicherheit.Pinantwort
import de.ble1st.vigil.ui.R
import de.ble1st.vigil.ui.gemeinsam.Zeitformat
import de.ble1st.vigil.ui.nachweis.NachweisAbhaengigkeiten
import de.ble1st.vigil.ui.nachweis.NachweisDialoge
import de.ble1st.vigil.ui.nachweis.Nachweisfluss
import de.ble1st.vigil.ui.schutz.Wertzeile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class IocAktion {
    SCHLUESSEL_GEWECHSELT,
    SCHLUESSEL_FEHLER,
    IMPORT_UEBERNOMMEN,
    IMPORT_FEHLER,
}

data class IocBild(
    val bestand: IocBestand,
    val pruefung: IocPruefung? = null,
    val aktion: IocAktion? = null,
)

data class IocZustand(
    val bild: IocBild? = null,
    val gelesen: Boolean = false,
    val laeuft: Boolean = false,
    val schluesselText: String = "",
    val schluesselFingerabdruck: String? = null,
    val schluesselFehler: Boolean = false,
)

interface IocAbhaengigkeiten : NachweisAbhaengigkeiten {
    suspend fun iocBild(): IocBild? = null

    suspend fun iocPruefen(quelle: Uri): IocPruefung? = null

    suspend fun iocImportierenMitPin(pin: CharArray): Pinantwort = Pinantwort.NichtPruefbar

    suspend fun iocSchluesselPruefen(text: String): String? = null

    suspend fun iocSchluesselMitPin(pin: CharArray, text: String): Pinantwort = Pinantwort.NichtPruefbar

    suspend fun iocVerwerfen() = Unit
}

class IocViewModel(private val abh: IocAbhaengigkeiten) : ViewModel() {
    private val zustand = MutableStateFlow(IocZustand())
    val stand: StateFlow<IocZustand> = zustand.asStateFlow()
    val bildschirmschutz: Boolean get() = abh.bildschirmschutz
    val fluss = Nachweisfluss(abh, viewModelScope) { fertig() }

    fun laden() {
        viewModelScope.launch { neuLesen() }
    }

    fun pruefen(quelle: Uri?) {
        if (quelle == null || zustand.value.laeuft) return
        zustand.update { it.copy(laeuft = true) }
        viewModelScope.launch {
            abh.iocPruefen(quelle)
            neuLesen()
        }
    }

    fun importieren() {
        if (zustand.value.laeuft || zustand.value.bild?.pruefung?.erlaubt != true) return
        zustand.update { it.copy(laeuft = true) }
        fluss.mitPin(abh::iocImportierenMitPin)
    }

    fun verwerfen() {
        if (zustand.value.laeuft) return
        viewModelScope.launch {
            abh.iocVerwerfen()
            neuLesen()
        }
    }

    fun schluesselText(text: String) {
        zustand.update {
            it.copy(schluesselText = text, schluesselFingerabdruck = null, schluesselFehler = false)
        }
    }

    fun schluesselPruefen() {
        if (zustand.value.laeuft || zustand.value.schluesselText.isBlank()) return
        zustand.update { it.copy(laeuft = true, schluesselFehler = false) }
        viewModelScope.launch {
            val fingerabdruck = abh.iocSchluesselPruefen(zustand.value.schluesselText)
            zustand.update {
                it.copy(
                    laeuft = false,
                    schluesselFingerabdruck = fingerabdruck,
                    schluesselFehler = fingerabdruck == null,
                )
            }
        }
    }

    fun schluesselVertrauen() {
        if (zustand.value.laeuft || zustand.value.schluesselFingerabdruck == null) return
        zustand.update { it.copy(laeuft = true) }
        fluss.mitPin { pin -> abh.iocSchluesselMitPin(pin, zustand.value.schluesselText) }
    }

    private fun fertig() {
        viewModelScope.launch { neuLesen() }
    }

    private suspend fun neuLesen() {
        val bild = abh.iocBild()
        zustand.update { it.copy(bild = bild, gelesen = true, laeuft = false) }
    }
}

@Composable
fun IocSeite(vm: IocViewModel, zurueck: () -> Unit) {
    LifecycleResumeEffect(vm) {
        vm.laden()
        onPauseOrDispose { }
    }
    val z by vm.stand.collectAsStateWithLifecycle()
    val waehlen = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { vm.pruefen(it) }
    IocInhalt(
        z,
        zurueck,
        { waehlen.launch(arrayOf(JSON, TEXT, OKTETT)) },
        vm::importieren,
        vm::verwerfen,
        vm::schluesselText,
        vm::schluesselPruefen,
        vm::schluesselVertrauen,
    )
    NachweisDialoge(vm.fluss, vm.bildschirmschutz)
}

@Composable
@Suppress("LongParameterList")
fun IocInhalt(
    z: IocZustand,
    zurueck: (() -> Unit)?,
    waehlen: () -> Unit,
    importieren: () -> Unit,
    verwerfen: () -> Unit,
    schluesselText: (String) -> Unit,
    schluesselPruefen: () -> Unit,
    schluesselVertrauen: () -> Unit,
) {
    VigilSeite(titel = stringResource(R.string.seite_ioc), zurueck = zurueck) {
        Text(stringResource(R.string.ioc_text), style = MaterialTheme.typography.bodyLarge)
        if (!z.gelesen) {
            Text(stringResource(R.string.einst_laedt))
            return@VigilSeite
        }
        val bild = z.bild
        if (bild == null) {
            Text(stringResource(R.string.ioc_unlesbar))
            return@VigilSeite
        }
        Bestand(bild.bestand)
        Schluessel(z, schluesselText, schluesselPruefen, schluesselVertrauen)
        Datei(z, waehlen, importieren, verwerfen)
        bild.aktion?.let {
            ListenAbschnitt(titel = stringResource(R.string.ioc_aktion)) {
                Text(stringResource(iocAktionText(it)), Modifier.testTag("ioc_aktion"))
            }
        }
    }
}

@Composable
private fun Bestand(bestand: IocBestand) {
    ListenAbschnitt(titel = stringResource(R.string.ioc_bestand)) {
        Wertzeile(
            stringResource(R.string.ioc_schluessel),
            bestand.schluesselSha256 ?: stringResource(R.string.ioc_kein_schluessel),
            code = true,
        )
        Wertzeile(stringResource(R.string.ioc_serie), bestand.serie.toString())
        Wertzeile(stringResource(R.string.ioc_anzahl), bestand.indikatoren.size.toString())
        if (bestand.serie > 0L) {
            Wertzeile(
                stringResource(R.string.ioc_gueltig_bis),
                Zeitformat.datumZeit(bestand.gueltigBisWandMs),
            )
        }
    }
}

@Composable
private fun Schluessel(
    z: IocZustand,
    text: (String) -> Unit,
    pruefen: () -> Unit,
    vertrauen: () -> Unit,
) {
    ListenAbschnitt(titel = stringResource(R.string.ioc_vertrauen)) {
        Text(stringResource(R.string.ioc_schluessel_text), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = z.schluesselText,
            onValueChange = text,
            enabled = !z.laeuft,
            minLines = 3,
            label = { Text(stringResource(R.string.ioc_public_key)) },
            modifier = Modifier.fillMaxWidth().testTag("ioc_schluessel_eingabe"),
        )
        OutlinedButton(
            onClick = pruefen,
            enabled = !z.laeuft && z.schluesselText.isNotBlank(),
            modifier = Modifier.iocKnopf("ioc_schluessel_pruefen"),
        ) {
            Text(stringResource(R.string.ioc_schluessel_pruefen))
        }
        if (z.schluesselFehler) Text(stringResource(R.string.ioc_schluessel_ungueltig))
        z.schluesselFingerabdruck?.let {
            Text(stringResource(R.string.ioc_schluessel_fingerabdruck, it), Modifier.testTag("ioc_fingerabdruck"))
        }
        Button(
            onClick = vertrauen,
            enabled = !z.laeuft && z.schluesselFingerabdruck != null,
            modifier = Modifier.iocKnopf("ioc_schluessel_vertrauen"),
        ) {
            Text(stringResource(R.string.ioc_schluessel_vertrauen))
        }
    }
}

@Composable
private fun Datei(z: IocZustand, waehlen: () -> Unit, importieren: () -> Unit, verwerfen: () -> Unit) {
    ListenAbschnitt(titel = stringResource(R.string.ioc_datei)) {
        Text(stringResource(R.string.ioc_datei_text), style = MaterialTheme.typography.bodyMedium)
        Button(
            onClick = waehlen,
            enabled = !z.laeuft,
            modifier = Modifier.iocKnopf("ioc_waehlen"),
        ) {
            Text(stringResource(R.string.ioc_waehlen))
        }
        val pruefung = z.bild?.pruefung
        if (pruefung != null) {
            val datei = pruefung.datei
            if (pruefung.erlaubt && datei != null) {
                Text(stringResource(R.string.ioc_signatur_ok), Modifier.testTag("ioc_signatur_ok"))
                Text(
                    pluralStringResource(
                        R.plurals.ioc_datei_details,
                        datei.indikatoren.size,
                        datei.serie,
                        datei.indikatoren.size,
                    ),
                )
                Text(
                    stringResource(
                        R.string.ioc_gueltig_bis_wert,
                        Zeitformat.datumZeit(datei.gueltigBisWandMs),
                    ),
                )
                Button(
                    onClick = importieren,
                    enabled = !z.laeuft,
                    modifier = Modifier.iocKnopf("ioc_importieren"),
                ) {
                    Text(stringResource(R.string.ioc_importieren))
                }
            } else {
                Text(
                    stringResource(R.string.ioc_fehler_format, stringResource(iocFehlerText(pruefung.fehler))),
                    Modifier.testTag("ioc_fehler"),
                )
            }
            OutlinedButton(
                onClick = verwerfen,
                enabled = !z.laeuft,
                modifier = Modifier.iocKnopf("ioc_verwerfen"),
            ) {
                Text(stringResource(R.string.ioc_verwerfen))
            }
        }
    }
}

@StringRes
fun iocFehlerText(fehler: IocFehler?): Int = when (fehler) {
    IocFehler.DATEI_LESEN -> R.string.ioc_fehler_lesen
    IocFehler.DATEI_ZU_GROSS -> R.string.ioc_fehler_gross
    IocFehler.FORMAT -> R.string.ioc_fehler_aufbau
    IocFehler.BESTAND_UNLESBAR -> R.string.ioc_unlesbar
    IocFehler.KEIN_SCHLUESSEL -> R.string.ioc_fehler_kein_schluessel
    IocFehler.SIGNATUR_UNGUELTIG -> R.string.ioc_fehler_signatur
    IocFehler.ABGELAUFEN -> R.string.ioc_fehler_abgelaufen
    IocFehler.SERIE_NICHT_NEUER -> R.string.ioc_fehler_serie
    IocFehler.INDIKATOR_UNGUELTIG -> R.string.ioc_fehler_indikator
    IocFehler.SCHREIBEN -> R.string.ioc_fehler_schreiben
    null -> R.string.ioc_fehler_aufbau
}

@StringRes
private fun iocAktionText(aktion: IocAktion): Int = when (aktion) {
    IocAktion.SCHLUESSEL_GEWECHSELT -> R.string.ioc_aktion_schluessel_ok
    IocAktion.SCHLUESSEL_FEHLER -> R.string.ioc_aktion_schluessel_fehler
    IocAktion.IMPORT_UEBERNOMMEN -> R.string.ioc_aktion_import_ok
    IocAktion.IMPORT_FEHLER -> R.string.ioc_aktion_import_fehler
}

private const val JSON = "application/json"
private const val TEXT = "text/plain"
private const val OKTETT = "application/octet-stream"

private fun Modifier.iocKnopf(tag: String): Modifier =
    fillMaxWidth().heightIn(min = VigilAbstand.trefferMin).testTag(tag)

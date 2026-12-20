package de.ble1st.vigil.ui.ausnahmen

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ble1st.vigil.design.VigilAbstand
import de.ble1st.vigil.design.komponenten.ListenAbschnitt
import de.ble1st.vigil.design.komponenten.VigilKarte
import de.ble1st.vigil.design.komponenten.VigilSeite
import de.ble1st.vigil.ui.R
import de.ble1st.vigil.ui.frist.FristListeInhalt
import de.ble1st.vigil.ui.frist.FristViewModel
import de.ble1st.vigil.ui.frist.FristZustand
import de.ble1st.vigil.ui.frist.Fristaktionen
import de.ble1st.vigil.ui.gemeinsam.Zeitformat
import de.ble1st.vigil.ui.nachweis.NachweisDialoge

@Composable
fun AusnahmenSeite(vm: AusnahmenViewModel, fristVm: FristViewModel, zurueck: () -> Unit) {
    LifecycleResumeEffect(vm, fristVm) {
        vm.laden()
        fristVm.laden()
        onPauseOrDispose { }
    }
    val z by vm.stand.collectAsStateWithLifecycle()
    val fristen by fristVm.stand.collectAsStateWithLifecycle()
    AusnahmenInhalt(
        z,
        fristen,
        Fristaktionen(fristVm::jetzt, fristVm::abbrechen, fristVm::verlaengern),
        zurueck,
        vm::entziehen,
    )
    NachweisDialoge(fristVm.fluss, fristVm.bildschirmschutz)
}

@Composable
fun AusnahmenInhalt(
    z: AusnahmenZustand,
    fristen: FristZustand,
    fristAktionen: Fristaktionen,
    zurueck: (() -> Unit)?,
    onEntziehen: (Vertrauensschluessel) -> Unit,
) {
    VigilSeite(titel = stringResource(R.string.seite_ausnahmen), zurueck = zurueck) {
        if (!z.geladen || !fristen.gelesen) {
            Text(stringResource(R.string.prot_laedt), style = MaterialTheme.typography.bodyLarge)
            return@VigilSeite
        }
        if (z.unvollstaendig || fristen.offene == null) {
            Text(
                stringResource(R.string.ausnahmen_unvollstaendig),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("ausnahmen_unvollstaendig"),
            )
        }
        if (z.fehler || fristen.fehler) {
            Text(
                stringResource(R.string.ausnahmen_aktion_fehler),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("ausnahmen_fehler"),
            )
        }
        Vertrauensart.entries.forEach { art ->
            val eintraege = z.eintraege.filter { it.schluessel.art == art }
            if (eintraege.isNotEmpty()) {
                ListenAbschnitt(titel = stringResource(art.titel)) {
                    eintraege.forEach { eintrag -> Vertrauenskarte(eintrag, z.laeuft, onEntziehen) }
                }
            }
        }
        FristListeInhalt(fristen, fristAktionen)
        if (z.eintraege.isEmpty() && fristen.offene?.isEmpty() == true) {
            Text(
                stringResource(R.string.ausnahmen_leer),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag("ausnahmen_leer"),
            )
        }
    }
}

@Composable
private fun Vertrauenskarte(
    eintrag: Vertrauenseintrag,
    laeuft: Boolean,
    onEntziehen: (Vertrauensschluessel) -> Unit,
) {
    VigilKarte {
        Text(eintrag.titel, style = MaterialTheme.typography.titleSmall)
        if (eintrag.zusatz.isNotEmpty()) {
            Text(eintrag.zusatz, style = MaterialTheme.typography.bodyMedium)
        }
        if (eintrag.seitWandMs > 0L) {
            Text(
                stringResource(R.string.vertrauen_seit, Zeitformat.datumZeit(eintrag.seitWandMs)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        OutlinedButton(
            onClick = { onEntziehen(eintrag.schluessel) },
            enabled = !laeuft,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = VigilAbstand.trefferMin)
                .testTag("vertrauen_entziehen_${eintrag.schluessel.art.name}_${eintrag.schluessel.id}"),
        ) {
            Text(stringResource(R.string.vertrauen_entziehen))
        }
    }
}

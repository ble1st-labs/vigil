package de.ble1st.vigil.ui.suche

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ble1st.vigil.design.VigilAbstand
import de.ble1st.vigil.design.komponenten.ListenAbschnitt
import de.ble1st.vigil.design.komponenten.NavigationsZeile
import de.ble1st.vigil.design.komponenten.Trennlinie
import de.ble1st.vigil.design.komponenten.VigilSeite
import de.ble1st.vigil.ui.R

@Composable
fun GlobaleSucheSeite(
    vm: GlobaleSucheViewModel,
    zurueck: () -> Unit,
    onTreffer: (GlobalerTreffer) -> Unit,
) {
    LifecycleResumeEffect(vm) {
        vm.laden()
        onPauseOrDispose { }
    }
    val z by vm.stand.collectAsStateWithLifecycle()
    GlobaleSucheInhalt(z, zurueck, vm::suche, vm::kategorieUmschalten, onTreffer)
}

@Composable
fun GlobaleSucheInhalt(
    z: GlobaleSucheZustand,
    zurueck: (() -> Unit)?,
    onSuche: (String) -> Unit,
    onKategorie: (GlobaleKategorie) -> Unit,
    onTreffer: (GlobalerTreffer) -> Unit,
) {
    VigilSeite(titel = stringResource(R.string.seite_globale_suche), zurueck = zurueck) {
        SuchFeld(
            z.anfrage,
            onSuche,
            label = R.string.globale_suche_feld,
            testTag = "globale_suche_feld",
        )
        Text(stringResource(R.string.suche_filter), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(VigilAbstand.s)) {
            GlobaleKategorie.entries.forEach { kategorie ->
                FilterChip(
                    selected = kategorie in z.kategorien,
                    onClick = { onKategorie(kategorie) },
                    label = { Text(stringResource(kategorie.titel)) },
                    modifier = Modifier
                        .heightIn(min = VigilAbstand.trefferMin)
                        .testTag("globale_kategorie_${kategorie.name}"),
                )
            }
        }
        if (!z.geladen) {
            Text(stringResource(R.string.prot_laedt), style = MaterialTheme.typography.bodyLarge)
            return@VigilSeite
        }
        if (z.unvollstaendig) {
            Text(
                stringResource(R.string.globale_suche_unvollstaendig),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("globale_suche_unvollstaendig"),
            )
        }
        if (Suchnormalisierung.normalisiere(z.anfrage).length < Suchnormalisierung.MIN_ANFRAGE) {
            Text(stringResource(R.string.globale_suche_hinweis), style = MaterialTheme.typography.bodyLarge)
            return@VigilSeite
        }
        Text(
            pluralStringResource(R.plurals.globale_suche_anzahl, z.treffer.size, z.treffer.size),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("globale_suche_anzahl"),
        )
        if (z.treffer.isEmpty()) {
            Text(
                stringResource(R.string.globale_suche_keine_treffer),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag("globale_suche_keine_treffer"),
            )
            return@VigilSeite
        }
        GlobaleKategorie.entries.forEach { kategorie ->
            val treffer = z.treffer.filter { it.eintrag.kategorie == kategorie }
            if (treffer.isNotEmpty()) {
                ListenAbschnitt(titel = stringResource(kategorie.titel)) {
                    treffer.forEachIndexed { index, zeile ->
                        if (index > 0) Trennlinie()
                        NavigationsZeile(
                            titel = zeile.eintrag.titel,
                            untertitel = zeile.eintrag.beschreibung.ifEmpty { null },
                            onClick = { onTreffer(zeile) },
                            modifier = Modifier.testTag("globaler_treffer_${kategorie.name}_${zeile.eintrag.id}"),
                        )
                    }
                }
            }
        }
    }
}

package de.ble1st.vigil.ui.einstellungen

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import de.ble1st.vigil.design.komponenten.ListenAbschnitt
import de.ble1st.vigil.design.komponenten.VigilSeite
import de.ble1st.vigil.ui.R

/** Asset-Name der eigenen Lizenz (liegt im Wurzelverzeichnis des Repos). */
private const val ASSET_EIGENE_LIZENZ = "LICENSE"

/** Asset-Name der Drittanbieter-Hinweise (liegt im Wurzelverzeichnis des Repos). */
private const val ASSET_DRITTANBIETER = "THIRD-PARTY-NOTICES.md"

/**
 * Seite `Lizenzen` (unter Einstellungen › Info): zeigt die eigene Lizenz ([ASSET_EIGENE_LIZENZ]) und
 * die Drittanbieter-Hinweise ([ASSET_DRITTANBIETER]) unverändert an. Beide Dateien liegen im
 * Wurzelverzeichnis des Repos und werden vom Gradle-Task `kopiereLizenzen` in `:ui` in die App-Assets
 * kopiert – es gibt keine zweite Textquelle im Quellcode. Monospace und auswählbar
 * (`SelectionContainer`) für Kopieren; die Seite braucht kein ViewModel (statischer Text).
 */
@Composable
fun LizenzSeite(zurueck: () -> Unit) {
    val kontext = LocalContext.current
    var eigeneLizenz by remember { mutableStateOf("") }
    var drittanbieterHinweise by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        eigeneLizenz = kontext.assets.open(ASSET_EIGENE_LIZENZ).bufferedReader().use { it.readText() }
        drittanbieterHinweise = kontext.assets.open(ASSET_DRITTANBIETER).bufferedReader().use { it.readText() }
    }

    VigilSeite(titel = stringResource(R.string.seite_lizenzen), zurueck = zurueck) {
        ListenAbschnitt(titel = stringResource(R.string.lizenz_eigene)) {
            SelectionContainer {
                Text(
                    text = eigeneLizenz,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
        }
        ListenAbschnitt(titel = stringResource(R.string.lizenz_drittanbieter)) {
            SelectionContainer {
                Text(
                    text = drittanbieterHinweise,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
        }
    }
}

package de.ble1st.vigil.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import de.ble1st.vigil.design.VigilTheme
import de.ble1st.vigil.kern.update.Paketstand
import de.ble1st.vigil.kern.update.Updatelage
import de.ble1st.vigil.kern.update.Updatepruefung
import de.ble1st.vigil.kern.update.Updateregeln
import de.ble1st.vigil.ui.einstellungen.UpdateInhalt
import de.ble1st.vigil.ui.einstellungen.UpdateZustand
import de.ble1st.vigil.ui.einstellungen.Updatebild
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val zertifikat = setOf("AA")

private fun updatepruefung(mitDiff: Boolean = true): Updatepruefung {
    val installiert = Paketstand(
        "de.ble1st.vigil",
        7,
        "0.7.0",
        zertifikat,
        rechte = setOf("android.permission.CAMERA", "android.permission.ACCESS_FINE_LOCATION"),
        komponenten = setOf("de.ble1st.vigil/.AltActivity"),
    )
    val kandidat = Paketstand(
        "de.ble1st.vigil",
        8,
        "0.8.0",
        zertifikat,
        rechte = if (mitDiff) {
            setOf("android.permission.CAMERA", "android.permission.RECORD_AUDIO")
        } else {
            installiert.rechte
        },
        komponenten = if (mitDiff) setOf("de.ble1st.vigil/.NeuActivity") else installiert.komponenten,
    )
    return Updateregeln.pruefen(
        Updatelage(
            eigenesPaket = "de.ble1st.vigil",
            installiert = installiert,
            kandidat = kandidat,
            groesse = 1_000,
            sha256 = "AB".repeat(32),
            deviceOwner = true,
            installSperre = false,
        ),
    )
}

private fun updatezustand(p: Updatepruefung) = UpdateZustand(
    Updatebild("0.7.0", 7, true, p, letztes = null, start = null, sitzungOffen = false),
    gelesen = true,
)

abstract class UpdateDiffBasis(
    private val neueRechte: String,
    private val mikrofon: String,
    private val entfernteRechte: String,
    private val standort: String,
    private val leer: String,
) {
    @get:Rule
    val regel = createComposeRule()

    @Test
    fun `neue und entfernte Rechte sowie Komponenten werden gezeigt`() {
        regel.setContent {
            VigilTheme(dunkel = false) { UpdateInhalt(updatezustand(updatepruefung()), {}, {}, {}, {}) }
        }
        regel.onNodeWithTag("up_diff_rechte_neu").performScrollTo().assertExists()
        regel.onNodeWithText(neueRechte).assertExists()
        regel.onNodeWithText("• $mikrofon").assertExists()
        regel.onNodeWithTag("up_diff_rechte_entfernt").performScrollTo().assertExists()
        regel.onNodeWithText(entfernteRechte).assertExists()
        regel.onNodeWithText("• $standort").assertExists()
        regel.onNodeWithTag("up_diff_komponenten_neu").performScrollTo().assertExists()
        regel.onNodeWithText("• de.ble1st.vigil/.NeuActivity").assertExists()
        regel.onNodeWithTag("up_diff_komponenten_entfernt").performScrollTo().assertExists()
        regel.onNodeWithText("• de.ble1st.vigil/.AltActivity").assertExists()
        regel.onNodeWithTag("up_installieren").performScrollTo().assertExists()
    }

    @Test
    fun `gleicher Manifeststand meldet ausdruecklich keine Aenderung`() {
        regel.setContent {
            VigilTheme(dunkel = false) { UpdateInhalt(updatezustand(updatepruefung(false)), {}, {}, {}, {}) }
        }
        regel.onNodeWithTag("up_diff_leer").performScrollTo().assertExists()
        regel.onNodeWithText(leer).assertExists()
        regel.onNodeWithTag("up_diff_rechte_neu").assertDoesNotExist()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de-w411dp-h4000dp-xhdpi")
class UpdateDiffDeutschTest : UpdateDiffBasis(
    "Neue Rechte",
    "Mikrofon",
    "Entfernte Rechte",
    "Genauer Standort",
    "Keine Änderungen an Rechten oder Komponenten.",
)

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w411dp-h4000dp-xhdpi")
class UpdateDiffEnglischTest : UpdateDiffBasis(
    "New permissions",
    "Microphone",
    "Removed permissions",
    "Precise location",
    "No permission or component changes.",
)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "de-w411dp-h4000dp-mdpi")
class UpdateDiffBildTest {
    @get:Rule
    val regel = createComposeRule()

    @Test
    fun `Diff-Abschnitt hell und dunkel`() {
        var dunkel by mutableStateOf(false)
        regel.setContent {
            VigilTheme(dunkel = dunkel) { UpdateInhalt(updatezustand(updatepruefung()), {}, {}, {}, {}) }
        }
        listOf(false, true).forEach { d ->
            regel.runOnIdle { dunkel = d }
            regel.zeichneFrame()
            regel.pruefeKeinAbgeschnittenerText()
            regel.onNodeWithTag("up_diff").captureRoboImage(
                "src/test/screenshots/update_diff_${if (d) "dunkel" else "hell"}.png",
            )
        }
    }
}

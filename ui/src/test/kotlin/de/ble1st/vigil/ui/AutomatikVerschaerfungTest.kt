package de.ble1st.vigil.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import de.ble1st.vigil.design.VigilTheme
import de.ble1st.vigil.kern.modell.Einstellwerte
import de.ble1st.vigil.ui.waechter.AutomatikInhalt
import de.ble1st.vigil.ui.waechter.AutomatikZustand
import de.ble1st.vigil.ui.waechter.Automatikbedienung
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun verschaerfungszustand(werte: Einstellwerte): AutomatikZustand {
    val s = runBlocking { TestOberflaeche().apply { this.werte = werte }.automatikstand() }
    return AutomatikZustand(s, gelesen = true)
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de-w411dp-h4000dp-xhdpi")
class AutomatikVerschaerfungTest {
    @get:Rule
    val regel = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `Schalter aktiviert die Standardzeit`() {
        var neu: Einstellwerte? = null
        val b = Automatikbedienung(werte = { neu = it })
        regel.setContent {
            VigilTheme(dunkel = false) { AutomatikInhalt(verschaerfungszustand(Einstellwerte()), {}, {}, b) }
        }
        regel.onNodeWithTag("au_verschaerfung").performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
            .performClick()
        assertEquals(Einstellwerte.NEUSTART_STANDARD, neu?.verschaerfungMinute)
        regel.onNodeWithTag("au_verschaerfung_zeit").assertDoesNotExist()
    }

    @Test
    fun `aktive Zeit wird angezeigt und der Schalter deaktiviert den Termin`() {
        var neu: Einstellwerte? = Einstellwerte(verschaerfungMinute = 720)
        val b = Automatikbedienung(werte = { neu = it })
        regel.setContent {
            VigilTheme(dunkel = false) {
                AutomatikInhalt(verschaerfungszustand(Einstellwerte(verschaerfungMinute = 720)), {}, {}, b)
            }
        }
        regel.onNodeWithTag("au_verschaerfung_zeit").performScrollTo().assertExists()
        regel.onNodeWithText("12:00").assertExists()
        regel.onNodeWithTag("au_verschaerfung").performClick()
        assertNull(neu?.verschaerfungMinute)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w411dp-h4000dp-xhdpi")
class AutomatikVerschaerfungEnglischTest {
    @get:Rule
    val regel = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `englische Texte ohne deutschen Rest`() {
        regel.setContent {
            VigilTheme(dunkel = false) {
                AutomatikInhalt(verschaerfungszustand(Einstellwerte()), {}, {}, Automatikbedienung())
            }
        }
        regel.onNodeWithTag("au_verschaerfung").performScrollTo()
        regel.onNodeWithText("Scheduled tightening").assertExists()
        regel.onNodeWithText("Switch to Fortress daily").assertExists()
        regel.onNodeWithText("Zeitgesteuerte Verschärfung").assertDoesNotExist()
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "de-w411dp-h4000dp-mdpi")
class AutomatikVerschaerfungBildTest {
    @get:Rule
    val regel = createComposeRule()

    @Test
    fun `Abschnitt mit Uhrzeitauswahl hell und dunkel`() {
        var dunkel by mutableStateOf(false)
        regel.setContent {
            VigilTheme(dunkel = dunkel) {
                AutomatikInhalt(
                    verschaerfungszustand(Einstellwerte(verschaerfungMinute = 720)),
                    {},
                    {},
                    Automatikbedienung(),
                )
            }
        }
        listOf(false, true).forEach { d ->
            regel.runOnIdle { dunkel = d }
            regel.zeichneFrame()
            regel.pruefeKeinAbgeschnittenerText()
            regel.onNodeWithTag("au_verschaerfung_abschnitt").captureRoboImage(
                "src/test/screenshots/automatik_verschaerfung_${if (d) "dunkel" else "hell"}.png",
            )
        }
    }
}

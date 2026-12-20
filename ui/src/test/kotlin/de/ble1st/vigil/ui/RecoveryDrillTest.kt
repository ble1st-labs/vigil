package de.ble1st.vigil.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureRoboImage
import de.ble1st.vigil.design.VigilTheme
import de.ble1st.vigil.ui.einstellungen.CodesDrillZustand
import de.ble1st.vigil.ui.einstellungen.CodesInhalt
import de.ble1st.vigil.ui.einstellungen.CodesSeite
import de.ble1st.vigil.ui.einstellungen.EinstellungenViewModel
import de.ble1st.vigil.ui.einstellungen.EinstellungenZustand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de-w411dp-h4000dp-xhdpi")
class RecoveryDrillComposeTest {
    @get:Rule
    val regel = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun zurueck() = Dispatchers.resetMain()

    @Test
    fun `gueltiger Code wird in der Seite geprueft und bleibt gueltig`() {
        val ui = TestOberflaeche()
        ui.nachweis.pinSetzen("482915".toCharArray(), "482915".toCharArray())
        val code = checkNotNull(ui.nachweis.codesErzeugen(ersetzen = false)).first()
        val vm = EinstellungenViewModel(ui)
        regel.setContent { CodesSeite(vm, {}) }
        regel.onNodeWithTag("codes_drill_feld").performScrollTo().performTextInput(code)
        regel.onNodeWithTag("codes_drill_knopf").performScrollTo().performClick()
        regel.onNodeWithTag("codes_drill_meldung").performScrollTo()
            .assertTextEquals("Code gültig – er wurde nicht verbraucht.")
        assertEquals(5, ui.ablage.stand.codes?.uebrig)
        assertEquals(5, vm.stand.value.lage?.codesUebrig)
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "de-w411dp-h4000dp-mdpi")
class RecoveryDrillBildTest {
    @get:Rule
    val regel = createComposeRule()

    @Test
    fun `Drill-Abschnitt hell und dunkel`() {
        val ui = TestOberflaeche()
        ui.nachweis.pinSetzen("482915".toCharArray(), "482915".toCharArray())
        ui.nachweis.codesErzeugen(ersetzen = false)
        val z = EinstellungenZustand(
            lage = runBlocking { ui.einstellungslage() },
            drill = CodesDrillZustand(meldung = R.string.codes_drill_ok, erfolg = true),
        )
        var dunkel by mutableStateOf(false)
        regel.setContent {
            VigilTheme(dunkel = dunkel) { CodesInhalt(z, false, {}, {}, {}) }
        }
        listOf(false, true).forEach { d ->
            regel.runOnIdle { dunkel = d }
            regel.zeichneFrame()
            regel.pruefeKeinAbgeschnittenerText()
            regel.onNodeWithTag("codes_drill").captureRoboImage(
                "src/test/screenshots/codes_drill_${if (d) "dunkel" else "hell"}.png",
            )
        }
    }
}

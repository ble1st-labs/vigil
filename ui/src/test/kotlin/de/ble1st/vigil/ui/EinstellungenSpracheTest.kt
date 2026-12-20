package de.ble1st.vigil.ui

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.ble1st.vigil.design.VigilTheme
import de.ble1st.vigil.ui.R
import de.ble1st.vigil.ui.einstellungen.AppSprache
import de.ble1st.vigil.ui.einstellungen.EinstellungenInhalt
import de.ble1st.vigil.ui.einstellungen.EinstellungenViewModel
import de.ble1st.vigil.ui.einstellungen.Einstellungswege
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

@OptIn(ExperimentalCoroutinesApi::class)
abstract class SpracheBasis(private val system: String, private val englisch: String) {
    @get:Rule
    val regel = createComposeRule()

    protected lateinit var ui: TestOberflaeche
    protected lateinit var vm: EinstellungenViewModel

    @Before
    fun main() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        ui = TestOberflaeche()
        vm = EinstellungenViewModel(ui).also { it.laden() }
    }

    @After
    fun zurueck() = Dispatchers.resetMain()

    @Test
    fun `System Deutsch und Englisch sind waehlbar und werden zurueckgelesen`() {
        regel.setContent {
            val z by vm.stand.collectAsState()
            VigilTheme(dunkel = false) {
                EinstellungenInhalt(
                    z = z,
                    zurueck = {},
                    wege = Einstellungswege(),
                    hinweise = {},
                    biometrie = {},
                    sprache = vm.sprache,
                    exportieren = {},
                )
            }
        }
        regel.onNodeWithText(system).assertExists()
        regel.onNodeWithText("Deutsch").assertExists()
        regel.onNodeWithText(englisch).assertExists()
        regel.onNodeWithTag("einst_sprache_system").assertIsSelected()
        regel.onNodeWithTag("einst_sprache_de").performClick()
        regel.runOnIdle {
            assertEquals(AppSprache.DEUTSCH, ui.sprache)
            assertEquals(AppSprache.DEUTSCH, vm.stand.value.lage?.sprache)
        }
        regel.onNodeWithTag("einst_sprache_de").assertIsSelected()
        regel.onNodeWithTag("einst_sprache_en").performClick()
        regel.runOnIdle { assertEquals(AppSprache.ENGLISCH, ui.sprache) }
        regel.onNodeWithTag("einst_sprache_system").performClick()
        regel.runOnIdle { assertEquals(AppSprache.SYSTEM, ui.sprache) }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w411dp-h2400dp-xhdpi")
class EinstellungenSpracheEnglischTest : SpracheBasis("System", "English")

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de-w411dp-h2400dp-xhdpi")
class EinstellungenSpracheDeutschTest : SpracheBasis("System", "Englisch")

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de-w411dp-h2400dp-xhdpi")
class EinstellungenSpracheFehlerTest {
    @get:Rule
    val regel = createComposeRule()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun zurueck() = Dispatchers.resetMain()

    @Test
    fun `fehlgeschlagene Aenderung bleibt beim alten Wert und meldet den Fehler`() {
        val ui = TestOberflaeche().apply { spracheSetzenOk = false }
        val vm = EinstellungenViewModel(ui).also { it.laden() }
        regel.setContent {
            val z by vm.stand.collectAsState()
            VigilTheme(dunkel = false) {
                EinstellungenInhalt(z, {}, Einstellungswege(), {}, {}, vm.sprache, {})
            }
        }
        regel.onNodeWithTag("einst_sprache_en").performClick()
        regel.runOnIdle {
            assertEquals(AppSprache.SYSTEM, ui.sprache)
            assertEquals(R.string.einst_sprache_fehler, vm.stand.value.meldung)
        }
    }
}

class AppSpracheTest {
    @Test
    fun `Android-Sprachlisten werden auf die drei Auswahlen abgebildet`() {
        assertEquals(AppSprache.SYSTEM, AppSprache.aus(""))
        assertEquals(AppSprache.DEUTSCH, AppSprache.aus("de-DE"))
        assertEquals(AppSprache.ENGLISCH, AppSprache.aus("en-US,de"))
    }
}

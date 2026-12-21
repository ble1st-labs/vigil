package de.ble1st.vigil.ui

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.ble1st.vigil.design.VigilTheme
import de.ble1st.vigil.kern.ioc.IocArt
import de.ble1st.vigil.kern.ioc.IocBestand
import de.ble1st.vigil.kern.ioc.IocDatei
import de.ble1st.vigil.kern.ioc.IocEintrag
import de.ble1st.vigil.kern.ioc.IocFehler
import de.ble1st.vigil.kern.ioc.IocFormat
import de.ble1st.vigil.kern.ioc.IocPruefung
import de.ble1st.vigil.kern.sicherheit.Pinantwort
import de.ble1st.vigil.ui.einstellungen.IocAktion
import de.ble1st.vigil.ui.einstellungen.IocBild
import de.ble1st.vigil.ui.einstellungen.IocInhalt
import de.ble1st.vigil.ui.einstellungen.IocViewModel
import de.ble1st.vigil.ui.einstellungen.IocZustand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class IocViewModelTest {
    private class Fake(val basis: TestOberflaeche = TestOberflaeche()) : Oberflaeche by basis {
        var bild = IocBild(IocBestand())
        var naechstePruefung: IocPruefung? = null
        var schluesselGueltig = true
        var importAufrufe = 0

        override suspend fun iocBild(): IocBild = bild

        override suspend fun iocPruefen(quelle: Uri): IocPruefung? {
            bild = bild.copy(pruefung = naechstePruefung, aktion = null)
            return naechstePruefung
        }

        override suspend fun iocImportierenMitPin(pin: CharArray): Pinantwort = basis.nachweis.mitPin(pin) {
            importAufrufe++
            bild = bild.copy(pruefung = null, aktion = IocAktion.IMPORT_UEBERNOMMEN)
        }

        override suspend fun iocSchluesselPruefen(text: String): String? =
            if (schluesselGueltig) "ab".repeat(32) else null

        override suspend fun iocSchluesselMitPin(pin: CharArray, text: String): Pinantwort =
            basis.nachweis.mitPin(pin) {
                bild = IocBild(
                    IocBestand(schluesselSha256 = "ab".repeat(32), oeffentlicherSchluessel = "YWI="),
                    aktion = IocAktion.SCHLUESSEL_GEWECHSELT,
                )
            }

        override suspend fun iocVerwerfen() {
            bild = bild.copy(pruefung = null, aktion = null)
        }
    }

    private lateinit var ui: Fake
    private lateinit var vm: IocViewModel

    @Before
    fun main() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        ui = Fake()
        ui.basis.nachweis.pinSetzen(PIN.toCharArray(), PIN.toCharArray())
        vm = IocViewModel(ui)
        vm.laden()
    }

    @After
    fun zurueck() = Dispatchers.resetMain()

    @Test
    fun `gueltige Datei wird erst nach frischer PIN importiert`() {
        ui.naechstePruefung = IocPruefung(datei = datei())
        vm.pruefen(Uri.parse("content://vigil/ioc.json"))
        assertTrue(vm.stand.value.bild?.pruefung?.erlaubt == true)
        vm.importieren()
        assertEquals(0, ui.importAufrufe)
        pinEingeben()
        assertEquals(1, ui.importAufrufe)
        assertEquals(IocAktion.IMPORT_UEBERNOMMEN, vm.stand.value.bild?.aktion)
        assertNull(vm.stand.value.bild?.pruefung)
    }

    @Test
    fun `abgelehnte Datei bietet keinen Import und Schluesseleingabe wird neu geprueft`() {
        ui.naechstePruefung = IocPruefung(IocFehler.SIGNATUR_UNGUELTIG, datei())
        vm.pruefen(Uri.parse("content://vigil/ioc.json"))
        vm.importieren()
        assertEquals(0, ui.importAufrufe)
        assertNull(vm.fluss.dialog.value)

        vm.schluesselText("YWI=")
        vm.schluesselPruefen()
        assertEquals("ab".repeat(32), vm.stand.value.schluesselFingerabdruck)
        vm.schluesselVertrauen()
        pinEingeben()
        assertEquals(IocAktion.SCHLUESSEL_GEWECHSELT, vm.stand.value.bild?.aktion)
        vm.schluesselText("fremd")
        assertNull(vm.stand.value.schluesselFingerabdruck)
        ui.schluesselGueltig = false
        vm.schluesselPruefen()
        assertTrue(vm.stand.value.schluesselFehler)
    }

    private fun pinEingeben() {
        PIN.forEach(vm.fluss::ziffer)
        vm.fluss.pinBestaetigen()
    }

    private companion object {
        const val PIN = "482915"
    }
}

@RunWith(RobolectricTestRunner::class)
class IocComposeTest {
    @get:Rule
    val regel = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `gueltige Pruefung zeigt Import`() {
        var importiert = 0
        regel.setContent {
            VigilTheme(dunkel = false) {
                IocInhalt(zustand(IocPruefung(datei = datei())), {}, {}, { importiert++ }, {}, {}, {}, {})
            }
        }
        regel.onNodeWithTag("ioc_importieren").performScrollTo().performClick()
        assertEquals(1, importiert)
    }

    @Test
    fun `Fehlerfall zeigt Grund und keinen Import`() {
        regel.setContent {
            VigilTheme(dunkel = false) {
                IocInhalt(zustand(IocPruefung(IocFehler.SIGNATUR_UNGUELTIG)), {}, {}, {}, {}, {}, {}, {})
            }
        }
        regel.onNodeWithTag("ioc_fehler").assertExists()
        regel.onNodeWithTag("ioc_importieren").assertDoesNotExist()
        regel.onNodeWithTag("ioc_schluessel_vertrauen").assertIsNotEnabled()
    }

    private fun zustand(pruefung: IocPruefung) = IocZustand(
        bild = IocBild(IocBestand(), pruefung),
        gelesen = true,
    )
}

private fun datei() = IocDatei(
    format = IocFormat.FORMAT,
    serie = 2L,
    gueltigBisWandMs = 2_000L,
    indikatoren = listOf(IocEintrag(IocArt.PAKET, "org.example.app")),
    signatur = "c2ln",
)

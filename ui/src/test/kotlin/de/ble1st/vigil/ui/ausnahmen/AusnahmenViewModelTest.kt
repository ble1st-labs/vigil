package de.ble1st.vigil.ui.ausnahmen

import de.ble1st.vigil.ui.TestOberflaeche
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AusnahmenViewModelTest {
    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun zurueck() = Dispatchers.resetMain()

    private fun eintrag(id: String) = Vertrauenseintrag(
        Vertrauensschluessel(Vertrauensart.APP, id),
        id,
    )

    @Test
    fun `Laden und Vertrauen entziehen aktualisiert die Liste`() {
        val ui = TestOberflaeche().apply {
            ausnahmen = Ausnahmenlage(listOf(eintrag("de.example.app")))
        }
        val vm = AusnahmenViewModel(ui)
        vm.laden()
        assertTrue(vm.stand.value.geladen)
        assertEquals(1, vm.stand.value.eintraege.size)
        vm.entziehen(Vertrauensschluessel(Vertrauensart.APP, "de.example.app"))
        assertEquals(listOf(Vertrauensschluessel(Vertrauensart.APP, "de.example.app")), ui.entzogene)
        assertTrue(vm.stand.value.eintraege.isEmpty())
        assertFalse(vm.stand.value.fehler)
    }

    @Test
    fun `Fehler und unlesbare Bereiche bleiben sichtbar`() {
        val ui = TestOberflaeche().apply {
            ausnahmen = Ausnahmenlage(listOf(eintrag("de.example.app")), unvollstaendig = true)
            entziehenErgebnis = false
        }
        val vm = AusnahmenViewModel(ui)
        vm.laden()
        assertTrue(vm.stand.value.unvollstaendig)
        vm.entziehen(Vertrauensschluessel(Vertrauensart.APP, "de.example.app"))
        assertTrue(vm.stand.value.fehler)
        assertEquals(1, vm.stand.value.eintraege.size)
        ui.ausnahmen = null
        vm.laden()
        assertTrue(vm.stand.value.unvollstaendig)
        assertTrue(vm.stand.value.eintraege.isEmpty())
    }
}

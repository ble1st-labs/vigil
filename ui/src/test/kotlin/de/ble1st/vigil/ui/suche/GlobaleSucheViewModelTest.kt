package de.ble1st.vigil.ui.suche

import androidx.test.core.app.ApplicationProvider
import de.ble1st.vigil.ui.M4Beispiele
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class GlobaleSucheViewModelTest {
    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun zurueck() = Dispatchers.resetMain()

    private fun vm(ui: TestOberflaeche) = GlobaleSucheViewModel(
        ui,
        emptyList(),
        ApplicationProvider.getApplicationContext(),
    )

    @Test
    fun `laden und Filtern nutzt Apps und Protokoll aus der Oberfläche`() {
        val ui = TestOberflaeche().apply {
            apps = M4Beispiele.apps
            zeilen = M4Beispiele.zeilen
        }
        val vm = vm(ui)
        vm.laden()
        assertTrue(vm.stand.value.geladen)
        assertFalse(vm.stand.value.unvollstaendig)
        vm.suche("Notizen")
        assertEquals(listOf("org.example.notizen"), vm.stand.value.treffer.map { it.eintrag.id })
        vm.kategorieUmschalten(GlobaleKategorie.PROTOKOLL)
        assertTrue(vm.stand.value.treffer.isEmpty())
        vm.suche("Overlay")
        assertTrue(vm.stand.value.treffer.all { it.eintrag.kategorie == GlobaleKategorie.PROTOKOLL })
    }

    @Test
    fun `unlesbare Bereiche werden ehrlich markiert`() {
        val ui = TestOberflaeche().apply {
            apps = null
            zeilen = null
        }
        val vm = vm(ui)
        vm.laden()
        assertTrue(vm.stand.value.geladen)
        assertTrue(vm.stand.value.unvollstaendig)
    }
}

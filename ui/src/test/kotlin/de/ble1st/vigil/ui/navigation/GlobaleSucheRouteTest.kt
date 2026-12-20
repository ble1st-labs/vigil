package de.ble1st.vigil.ui.navigation

import de.ble1st.vigil.ui.einstellungen.GeraetPruefen
import de.ble1st.vigil.ui.protokoll.ProtokollTrefferRoute
import de.ble1st.vigil.ui.schutz.AppDetailRoute
import de.ble1st.vigil.ui.schutz.Richtlinie
import de.ble1st.vigil.ui.suche.GlobaleKategorie
import de.ble1st.vigil.ui.suche.GlobaleSucheIndex
import de.ble1st.vigil.ui.suche.GlobalerEintrag
import de.ble1st.vigil.ui.suche.GlobalerTreffer
import de.ble1st.vigil.ui.waechter.WaechterDetail
import org.junit.Assert.assertEquals
import org.junit.Test

class GlobaleSucheRouteTest {
    private fun route(kategorie: GlobaleKategorie, id: String): Any? = globaleSucheRoute(
        GlobalerTreffer(GlobalerEintrag(kategorie, id, id), 0),
    )

    @Test
    fun `Treffer öffnen ihre vorhandenen Detailrouten`() {
        assertEquals(Seite.APPS.route, route(GlobaleKategorie.SEITEN, Seite.APPS.name))
        assertEquals(GeraetPruefen, route(GlobaleKategorie.SEITEN, GlobaleSucheIndex.GERAET_PRUEFEN))
        assertEquals(Richtlinie("camera_dpm"), route(GlobaleKategorie.RICHTLINIEN, "camera_dpm"))
        assertEquals(AppDetailRoute("de.example.app"), route(GlobaleKategorie.APPS, "de.example.app"))
        assertEquals(WaechterDetail("ADB"), route(GlobaleKategorie.WAECHTER, "ADB"))
        assertEquals(ProtokollTrefferRoute(7L), route(GlobaleKategorie.PROTOKOLL, "7"))
    }
}

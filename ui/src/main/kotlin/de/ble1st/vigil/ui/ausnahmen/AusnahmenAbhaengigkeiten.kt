package de.ble1st.vigil.ui.ausnahmen

import androidx.annotation.StringRes
import de.ble1st.vigil.ui.R

enum class Vertrauensart(@param:StringRes val titel: Int) {
    APP(R.string.vertrauen_art_app),
    NETZ(R.string.vertrauen_art_netz),
    WLAN(R.string.vertrauen_art_wlan),
    DISPLAY(R.string.vertrauen_art_display),
    WERKZEUG(R.string.vertrauen_art_werkzeug),
    ZUBEHOER(R.string.vertrauen_art_zubehoer),
}

data class Vertrauensschluessel(val art: Vertrauensart, val id: String)

data class Vertrauenseintrag(
    val schluessel: Vertrauensschluessel,
    val titel: String,
    val zusatz: String = "",
    val seitWandMs: Long = 0L,
)

data class Ausnahmenlage(
    val eintraege: List<Vertrauenseintrag> = emptyList(),
    val unvollstaendig: Boolean = false,
)

interface AusnahmenAbhaengigkeiten {
    suspend fun ausnahmenlage(): Ausnahmenlage? = null

    suspend fun vertrauenEntziehen(schluessel: Vertrauensschluessel): Boolean = false
}

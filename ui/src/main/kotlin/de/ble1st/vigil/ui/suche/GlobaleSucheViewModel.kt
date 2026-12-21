package de.ble1st.vigil.ui.suche

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.vigil.ui.Oberflaeche
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GlobaleSucheZustand(
    val anfrage: String = "",
    val kategorien: Set<GlobaleKategorie> = emptySet(),
    val treffer: List<GlobalerTreffer> = emptyList(),
    val geladen: Boolean = false,
    val unvollstaendig: Boolean = false,
)

class GlobaleSucheViewModel(
    private val abh: Oberflaeche,
    statisch: List<GlobalerEintrag>,
    private val app: Context,
) : ViewModel() {
    private val zustand = MutableStateFlow(GlobaleSucheZustand())
    val stand: StateFlow<GlobaleSucheZustand> = zustand.asStateFlow()
    private var index = GlobalerSuchindex(statisch)
    private val statisch = statisch.toList()

    fun laden() {
        viewModelScope.launch {
            val apps = abh.appslage()
            val protokoll = abh.protokollZeilen()
            val dynamisch = apps?.let { GlobaleSucheIndex.apps(app, it) }.orEmpty() +
                protokoll?.let { GlobaleSucheIndex.protokoll(app, it) }.orEmpty()
            index = GlobalerSuchindex(statisch + dynamisch)
            zustand.update {
                it.copy(
                    geladen = true,
                    unvollstaendig = apps == null || protokoll == null,
                )
            }
            auswerten()
        }
    }

    fun suche(anfrage: String) {
        zustand.update { it.copy(anfrage = anfrage) }
        auswerten()
    }

    fun kategorieUmschalten(kategorie: GlobaleKategorie) {
        zustand.update {
            val kategorien = if (kategorie in it.kategorien) {
                it.kategorien - kategorie
            } else {
                it.kategorien + kategorie
            }
            it.copy(kategorien = kategorien)
        }
        auswerten()
    }

    private fun auswerten() {
        val aktuell = zustand.value
        val treffer = index.suche(aktuell.anfrage, aktuell.kategorien)
        zustand.update { it.copy(treffer = treffer) }
    }
}

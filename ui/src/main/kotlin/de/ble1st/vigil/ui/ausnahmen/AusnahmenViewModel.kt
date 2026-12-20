package de.ble1st.vigil.ui.ausnahmen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AusnahmenZustand(
    val eintraege: List<Vertrauenseintrag> = emptyList(),
    val geladen: Boolean = false,
    val unvollstaendig: Boolean = false,
    val laeuft: Boolean = false,
    val fehler: Boolean = false,
)

class AusnahmenViewModel(private val abh: AusnahmenAbhaengigkeiten) : ViewModel() {
    private val zustand = MutableStateFlow(AusnahmenZustand())
    val stand: StateFlow<AusnahmenZustand> = zustand.asStateFlow()

    fun laden() {
        viewModelScope.launch { neuLesen() }
    }

    fun entziehen(schluessel: Vertrauensschluessel) {
        if (zustand.value.laeuft) return
        zustand.update { it.copy(laeuft = true, fehler = false) }
        viewModelScope.launch {
            val ok = abh.vertrauenEntziehen(schluessel)
            zustand.update { it.copy(laeuft = false, fehler = !ok) }
            neuLesen()
        }
    }

    private suspend fun neuLesen() {
        val lage = abh.ausnahmenlage()
        zustand.update {
            it.copy(
                eintraege = lage?.eintraege.orEmpty(),
                geladen = true,
                unvollstaendig = lage?.unvollstaendig != false,
            )
        }
    }
}

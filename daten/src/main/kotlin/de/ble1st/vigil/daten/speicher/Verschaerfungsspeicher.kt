package de.ble1st.vigil.daten.speicher

import de.ble1st.vigil.daten.datei.AtomareDatei
import de.ble1st.vigil.kern.verschaerfung.Verschaerfungsablage
import de.ble1st.vigil.kern.verschaerfung.Verschaerfungsstand
import kotlinx.serialization.Serializable
import java.io.File

class Verschaerfungsspeicher(datei: File) : Verschaerfungsablage {
    private val speicher = JsonSpeicher(AtomareDatei(datei), Form.serializer())

    @Synchronized
    override fun lesen(): Result<Verschaerfungsstand> = runCatching {
        speicher.lesen()?.let { Verschaerfungsstand(it.letzterTag) } ?: Verschaerfungsstand()
    }

    @Synchronized
    override fun schreiben(stand: Verschaerfungsstand): Result<Unit> =
        speicher.schreiben(Form(stand.letzterTag))

    @Serializable
    internal data class Form(val letzterTag: Long? = null)
}

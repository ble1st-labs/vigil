package de.ble1st.vigil.daten.speicher

import de.ble1st.vigil.daten.datei.AtomareDatei
import de.ble1st.vigil.kern.ioc.IocAblage
import de.ble1st.vigil.kern.ioc.IocBestand
import java.io.File

class IocSpeicher(datei: File) : IocAblage {
    private val speicher = JsonSpeicher(AtomareDatei(datei), IocBestand.serializer())

    @Synchronized
    override fun lesen(): IocBestand = speicher.lesen() ?: IocBestand()

    @Synchronized
    override fun schreiben(bestand: IocBestand): Result<Unit> = speicher.schreiben(bestand)
}

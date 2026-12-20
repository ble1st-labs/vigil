package de.ble1st.vigil.kern.ioc

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.Base64

enum class IocArt { PAKET, SIGNATUR_SHA256 }

@Serializable
data class IocEintrag(
    val art: IocArt,
    val wert: String,
    val beschreibung: String = "",
)

@Serializable
data class IocNutzlast(
    val format: String,
    val serie: Long,
    val gueltigBisWandMs: Long,
    val indikatoren: List<IocEintrag>,
)

@Serializable
data class IocDatei(
    val format: String,
    val serie: Long,
    val gueltigBisWandMs: Long,
    val indikatoren: List<IocEintrag>,
    val signatur: String,
)

@Serializable
data class IocBestand(
    val schluesselSha256: String? = null,
    val oeffentlicherSchluessel: String? = null,
    val serie: Long = 0L,
    val gueltigBisWandMs: Long = 0L,
    val indikatoren: List<IocEintrag> = emptyList(),
    val importiertWandMs: Long = 0L,
    val dateiSha256: String = "",
) {
    val konfiguriert: Boolean get() = schluesselSha256 != null && oeffentlicherSchluessel != null

    fun abgelaufen(jetztWandMs: Long): Boolean = serie > 0L && gueltigBisWandMs <= jetztWandMs

    fun aktiveIndikatoren(jetztWandMs: Long): List<IocEintrag> =
        if (serie > 0L && gueltigBisWandMs > jetztWandMs) indikatoren else emptyList()
}

interface IocAblage {
    fun lesen(): IocBestand

    fun schreiben(bestand: IocBestand): Result<Unit>
}

fun interface IocSignaturpruefer {
    fun pruefen(oeffentlicherSchluesselDer: ByteArray, daten: ByteArray, signatur: ByteArray): Boolean
}

enum class IocFehler {
    DATEI_LESEN,
    DATEI_ZU_GROSS,
    FORMAT,
    BESTAND_UNLESBAR,
    KEIN_SCHLUESSEL,
    SIGNATUR_UNGUELTIG,
    ABGELAUFEN,
    SERIE_NICHT_NEUER,
    INDIKATOR_UNGUELTIG,
    SCHREIBEN,
}

data class IocPruefung(
    val fehler: IocFehler? = null,
    val datei: IocDatei? = null,
    val dateiSha256: String = "",
) {
    val erlaubt: Boolean get() = fehler == null && datei != null
}

object IocFormat {
    const val FORMAT = "vigil-ioc/1"
    const val MAX_BYTES = 1024L * 1024L
    const val MAX_INDIKATOREN = 5_000
    const val MAX_BESCHREIBUNG = 160
    const val MAX_PAKETLAENGE = 255

    val json: Json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = false
    }

    fun nutzlast(datei: IocDatei): IocNutzlast = IocNutzlast(
        datei.format,
        datei.serie,
        datei.gueltigBisWandMs,
        datei.indikatoren,
    )

    fun datei(nutzlast: IocNutzlast, signatur: String): IocDatei = IocDatei(
        nutzlast.format,
        nutzlast.serie,
        nutzlast.gueltigBisWandMs,
        nutzlast.indikatoren,
        signatur,
    )

    fun signaturEingabe(nutzlast: IocNutzlast): ByteArray =
        json.encodeToString(IocNutzlast.serializer(), nutzlast).toByteArray(Charsets.UTF_8)

    fun signaturEingabe(datei: IocDatei): ByteArray = signaturEingabe(nutzlast(datei))

    fun text(datei: IocDatei): ByteArray =
        json.encodeToString(IocDatei.serializer(), datei).toByteArray(Charsets.UTF_8)

    fun lesen(bytes: ByteArray): IocDatei? = runCatching {
        json.decodeFromString(IocDatei.serializer(), String(bytes, Charsets.UTF_8))
    }.getOrNull()

    fun fingerabdruck(oeffentlicherSchluesselDer: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(oeffentlicherSchluesselDer)
            .joinToString("") { "%02x".format(it) }
}

class IocImport(
    private val ablage: IocAblage,
    private val signaturpruefer: IocSignaturpruefer,
    private val uhr: () -> Long,
) {
    fun bestand(): IocBestand = ablage.lesen()

    fun pruefen(bytes: ByteArray, dateiSha256: String): IocPruefung {
        val datei = if (bytes.size <= IocFormat.MAX_BYTES) IocFormat.lesen(bytes) else null
        val formatFehler = when {
            bytes.size > IocFormat.MAX_BYTES -> IocPruefung(IocFehler.DATEI_ZU_GROSS, dateiSha256 = dateiSha256)
            datei == null -> IocPruefung(IocFehler.FORMAT, dateiSha256 = dateiSha256)
            datei.format != IocFormat.FORMAT -> IocPruefung(IocFehler.FORMAT, datei, dateiSha256)
            else -> null
        }
        if (formatFehler != null) return formatFehler
        val bestand = runCatching { ablage.lesen() }.getOrNull()
        return mitBestandPruefen(checkNotNull(datei), bestand, dateiSha256)
    }

    fun uebernehmen(bytes: ByteArray, dateiSha256: String): IocPruefung {
        val pruefung = pruefen(bytes, dateiSha256)
        val datei = pruefung.datei
        if (!pruefung.erlaubt || datei == null) return pruefung
        val alt = runCatching { ablage.lesen() }.getOrNull()
        val neu = alt?.copy(
            serie = datei.serie,
            gueltigBisWandMs = datei.gueltigBisWandMs,
            indikatoren = datei.indikatoren,
            importiertWandMs = uhr(),
            dateiSha256 = dateiSha256,
        )
        return when {
            neu == null -> IocPruefung(IocFehler.BESTAND_UNLESBAR, datei, dateiSha256)
            ablage.schreiben(neu).isSuccess -> pruefung
            else -> IocPruefung(IocFehler.SCHREIBEN, datei, dateiSha256)
        }
    }

    private fun mitBestandPruefen(datei: IocDatei, bestand: IocBestand?, dateiSha256: String): IocPruefung =
        when {
            bestand == null -> IocPruefung(IocFehler.BESTAND_UNLESBAR, datei, dateiSha256)
            !bestand.konfiguriert -> IocPruefung(IocFehler.KEIN_SCHLUESSEL, datei, dateiSha256)
            !signaturGueltig(datei, bestand) -> IocPruefung(IocFehler.SIGNATUR_UNGUELTIG, datei, dateiSha256)
            else -> semantikPruefen(datei, bestand, uhr())?.let {
                IocPruefung(it, datei, dateiSha256)
            } ?: IocPruefung(datei = datei, dateiSha256 = dateiSha256)
        }

    fun vertrauen(oeffentlicherSchluesselDer: ByteArray): IocFehler? {
        val kodiert = Base64.getEncoder().encodeToString(oeffentlicherSchluesselDer)
        val neu = IocBestand(
            schluesselSha256 = IocFormat.fingerabdruck(oeffentlicherSchluesselDer),
            oeffentlicherSchluessel = kodiert,
        )
        return if (ablage.schreiben(neu).isSuccess) null else IocFehler.SCHREIBEN
    }

    private fun signaturGueltig(datei: IocDatei, bestand: IocBestand): Boolean {
        val schluessel = bestand.oeffentlicherSchluessel ?: return false
        return runCatching {
            val schluesselDer = Base64.getDecoder().decode(schluessel)
            val signatur = Base64.getDecoder().decode(datei.signatur)
            signaturpruefer.pruefen(schluesselDer, IocFormat.signaturEingabe(datei), signatur)
        }.getOrDefault(false)
    }

    private fun semantikPruefen(datei: IocDatei, bestand: IocBestand, jetztWandMs: Long): IocFehler? = when {
        datei.serie <= 0L -> IocFehler.FORMAT
        datei.gueltigBisWandMs <= jetztWandMs -> IocFehler.ABGELAUFEN
        datei.serie <= bestand.serie -> IocFehler.SERIE_NICHT_NEUER
        datei.indikatoren.size > IocFormat.MAX_INDIKATOREN -> IocFehler.INDIKATOR_UNGUELTIG
        datei.indikatoren.any { !indikatorGueltig(it) } -> IocFehler.INDIKATOR_UNGUELTIG
        datei.indikatoren.map { indikatorSchluessel(it) }.toSet().size != datei.indikatoren.size ->
            IocFehler.INDIKATOR_UNGUELTIG
        else -> null
    }

    private fun indikatorGueltig(eintrag: IocEintrag): Boolean {
        if (eintrag.beschreibung.length > IocFormat.MAX_BESCHREIBUNG ||
            eintrag.beschreibung.any { it.isISOControl() }) return false
        return when (eintrag.art) {
            IocArt.PAKET -> eintrag.wert.length <= IocFormat.MAX_PAKETLAENGE && paketRegex.matches(eintrag.wert)
            IocArt.SIGNATUR_SHA256 -> sha256Regex.matches(eintrag.wert)
        }
    }

    private fun indikatorSchluessel(eintrag: IocEintrag): String {
        val wert = if (eintrag.art == IocArt.SIGNATUR_SHA256) eintrag.wert.lowercase() else eintrag.wert
        return "${eintrag.art.name}:$wert"
    }

    private val paketRegex = Regex("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+")
    private val sha256Regex = Regex("[0-9a-fA-F]{64}")
}

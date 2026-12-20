package de.ble1st.vigil

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.ble1st.vigil.kern.ioc.IocArt
import de.ble1st.vigil.kern.ioc.IocEintrag
import de.ble1st.vigil.kern.ioc.IocFormat
import de.ble1st.vigil.kern.ioc.IocNutzlast
import de.ble1st.vigil.kern.sicherheit.Pinantwort
import de.ble1st.vigil.ui.einstellungen.IocAktion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class IocDienstTest {
    private val app = ApplicationProvider.getApplicationContext<VigilApplication>()

    @Test
    fun `realer Dienst prueft signierte Datei importiert mit PIN und wechselt den Schluessel`() {
        val d = app.dienste
        val ioc = IocDienst(d) { pin, aktion ->
            pin.fill('\u0000')
            aktion()
            Pinantwort.Bestanden
        }
        val erstesPaar = p256()
        val oeffentlich = Base64.getEncoder().encodeToString(erstesPaar.public.encoded)
        assertEquals(Pinantwort.Bestanden, aufStrang { ioc.schluesselMitPin(PIN.toCharArray(), oeffentlich) })
        val ausgang = aufStrang { d.daten.ioc.lesen() }
        assertEquals(IocFormat.fingerabdruck(erstesPaar.public.encoded), ausgang.schluesselSha256)

        val nutzlast = IocNutzlast(
            IocFormat.FORMAT,
            ausgang.serie + 1L,
            d.uhr.wandMs() + 60_000L,
            listOf(IocEintrag(IocArt.PAKET, "org.example.ioc", "Test")),
        )
        val bytes = IocFormat.text(IocFormat.datei(nutzlast, signatur(erstesPaar, nutzlast)))
        val datei = File(app.noBackupFilesDir, "ioc-dienst-test.json")
        datei.writeBytes(bytes)
        val eingang = Eingang(datei, bytes.size.toLong(), sha256(bytes))
        val pruefung = aufStrang { ioc.pruefenDatei(eingang) }
        assertTrue("$pruefung", pruefung.erlaubt)
        assertFalse(datei.exists())

        val import = aufStrang {
            val antwort = ioc.importierenMitPin(PIN.toCharArray())
            assertEquals(Pinantwort.Bestanden, antwort)
            assertEquals(IocAktion.IMPORT_UEBERNOMMEN, ioc.bild().aktion)
            assertEquals(nutzlast.serie, d.daten.ioc.lesen().serie)
            assertEquals(nutzlast.indikatoren, d.daten.ioc.lesen().indikatoren)
            antwort
        }
        assertEquals(Pinantwort.Bestanden, import)

        val zweitesPaar = p256()
        val wechsel = aufStrang {
            ioc.schluesselMitPin(
                PIN.toCharArray(),
                Base64.getEncoder().encodeToString(zweitesPaar.public.encoded),
            )
        }
        assertEquals(Pinantwort.Bestanden, wechsel)
        val geleert = aufStrang { d.daten.ioc.lesen() }
        assertEquals(0L, geleert.serie)
        assertTrue(geleert.indikatoren.isEmpty())
        assertEquals(IocFormat.fingerabdruck(zweitesPaar.public.encoded), geleert.schluesselSha256)
    }

    private fun <T> aufStrang(block: () -> T): T {
        val fertig = CountDownLatch(1)
        val ergebnis = AtomicReference<Result<T>?>()
        app.dienste.strang.einreihen {
            ergebnis.set(runCatching(block))
            fertig.countDown()
        }
        assertTrue("Strang hängt", fertig.await(60, TimeUnit.SECONDS))
        return checkNotNull(ergebnis.get()).getOrThrow()
    }

    private fun p256(): KeyPair = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()

    private fun signatur(paar: KeyPair, nutzlast: IocNutzlast): String =
        Base64.getEncoder().encodeToString(
            Signature.getInstance("SHA256withECDSA").run {
                initSign(paar.private)
                update(IocFormat.signaturEingabe(nutzlast))
                sign()
            },
        )

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02X".format(it) }

    private companion object {
        const val PIN = "482915"
    }
}

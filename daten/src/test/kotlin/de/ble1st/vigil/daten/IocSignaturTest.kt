package de.ble1st.vigil.daten

import de.ble1st.vigil.daten.ioc.IocSchluessel
import de.ble1st.vigil.daten.ioc.JcaIocSignaturpruefer
import de.ble1st.vigil.daten.speicher.IocSpeicher
import de.ble1st.vigil.kern.ioc.IocArt
import de.ble1st.vigil.kern.ioc.IocBestand
import de.ble1st.vigil.kern.ioc.IocEintrag
import de.ble1st.vigil.kern.ioc.IocFormat
import de.ble1st.vigil.kern.ioc.IocNutzlast
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class IocSignaturTest {
    @Test
    fun `echte P256 Signatur prueft Nutzlast und zeigt Manipulation`() {
        val paar = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()
        val nutzlast = IocNutzlast(
            IocFormat.FORMAT,
            3L,
            2_000L,
            listOf(IocEintrag(IocArt.PAKET, "org.example.app")),
        )
        val eingabe = IocFormat.signaturEingabe(nutzlast)
        val signatur = Signature.getInstance("SHA256withECDSA").run {
            initSign(paar.private)
            update(eingabe)
            sign()
        }
        val der = paar.public.encoded
        val pruefer = JcaIocSignaturpruefer()
        assertTrue(pruefer.pruefen(der, eingabe, signatur))
        assertFalse(pruefer.pruefen(der, eingabe + 1, signatur))
        assertArrayEquals(der, IocSchluessel.oeffentlichDer(Base64.getEncoder().encodeToString(der)))
        assertEquals(64, IocFormat.fingerabdruck(der).length)
    }

    @Test
    fun `nur oeffentliche P256 Schluessel werden als Vertrauenswurzel akzeptiert`() {
        val rsa = KeyPairGenerator.getInstance("RSA").apply { initialize(2_048) }.generateKeyPair()
        val p384 = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp384r1"))
        }.generateKeyPair()
        assertNull(IocSchluessel.oeffentlichDer(Base64.getEncoder().encodeToString(rsa.public.encoded)))
        assertNull(IocSchluessel.oeffentlichDer(Base64.getEncoder().encodeToString(p384.public.encoded)))
        assertNull(IocSchluessel.oeffentlichDer("nicht base64"))
        assertNotNull(IocSchluessel.oeffentlichDer(Base64.getEncoder().encodeToString(p256().public.encoded)))
    }

    @Test
    fun `kanonische Signatureingabe ist byte-stabil`() {
        val nutzlast = IocNutzlast(
            IocFormat.FORMAT,
            3L,
            2_000_000_000_000L,
            listOf(IocEintrag(IocArt.PAKET, "org.example.app", "Test")),
        )
        val erwartet = "{\"format\":\"vigil-ioc/1\",\"serie\":3,\"gueltigBisWandMs\":2000000000000," +
            "\"indikatoren\":[{\"art\":\"PAKET\",\"wert\":\"org.example.app\",\"beschreibung\":\"Test\"}]}"
        assertEquals(erwartet, String(IocFormat.signaturEingabe(nutzlast), Charsets.UTF_8))
    }

    @Test
    fun `Speicher Rundweg und Standard ohne Datei`() {
        val ordner = Files.createTempDirectory("vigil-ioc-test").toFile()
        try {
            val datei = File(ordner, "ioc.json")
            val speicher = IocSpeicher(datei)
            assertEquals(IocBestand(), speicher.lesen())
            val bestand = IocBestand(
                schluesselSha256 = "ab",
                oeffentlicherSchluessel = "YWI=",
                serie = 7L,
                gueltigBisWandMs = 2_000L,
                indikatoren = listOf(IocEintrag(IocArt.PAKET, "org.example.app")),
                importiertWandMs = 1_000L,
                dateiSha256 = "cd",
            )
            assertTrue(speicher.schreiben(bestand).isSuccess)
            assertEquals(bestand, IocSpeicher(datei).lesen())
        } finally {
            ordner.deleteRecursively()
        }
    }

    private fun p256() = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()
}

package de.ble1st.vigil.daten.ioc

import de.ble1st.vigil.kern.ioc.IocSignaturpruefer
import java.security.KeyFactory
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

class JcaIocSignaturpruefer : IocSignaturpruefer {
    override fun pruefen(oeffentlicherSchluesselDer: ByteArray, daten: ByteArray, signatur: ByteArray): Boolean =
        runCatching {
            val schluessel = KeyFactory.getInstance(EC).generatePublic(X509EncodedKeySpec(oeffentlicherSchluesselDer))
            if (schluessel !is ECPublicKey || !IocSchluessel.p256(schluessel)) return@runCatching false
            Signature.getInstance(VERFAHREN).run {
                initVerify(schluessel)
                update(daten)
                verify(signatur)
            }
        }.getOrDefault(false)

    private companion object {
        const val EC = "EC"
        const val VERFAHREN = "SHA256withECDSA"
    }
}

object IocSchluessel {
    private const val EC = "EC"
    private const val P256_ORDNUNG = "ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551"
    private const val MAX_TEXT = 16_384
    private const val P256_COFACTOR = 1
    private const val HEX_RADIX = 16

    fun oeffentlichDer(text: String): ByteArray? {
        val kompakt = text.filterNot { it.isWhitespace() }
        if (kompakt.isEmpty() || kompakt.length > MAX_TEXT) return null
        return runCatching {
            val der = Base64.getDecoder().decode(kompakt)
            val schluessel = KeyFactory.getInstance(EC).generatePublic(X509EncodedKeySpec(der)) as? ECPublicKey
                ?: return@runCatching null
            if (!p256(schluessel)) null else der
        }.getOrNull()
    }

    fun p256(schluessel: ECPublicKey): Boolean =
        schluessel.params.order.toString(HEX_RADIX).lowercase() == P256_ORDNUNG &&
            schluessel.params.cofactor == P256_COFACTOR
}

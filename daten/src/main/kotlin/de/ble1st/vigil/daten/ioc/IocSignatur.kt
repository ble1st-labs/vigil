package de.ble1st.vigil.daten.ioc

import de.ble1st.vigil.kern.ioc.IocSignaturpruefer
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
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
    private const val MAX_TEXT = 16_384
    private val p256Parameter = AlgorithmParameters.getInstance(EC).run {
        init(ECGenParameterSpec("secp256r1"))
        getParameterSpec(ECParameterSpec::class.java)
    }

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
        schluessel.params.order == p256Parameter.order &&
            schluessel.params.cofactor == p256Parameter.cofactor
}

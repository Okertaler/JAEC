package com.mailchat

import android.content.Context
import android.content.SharedPreferences
import com.mailchat.crypto.SmimeTrustService
import org.bouncycastle.cms.SignerInformation
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.BasicConstraints
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.GeneralName
import org.bouncycastle.asn1.x509.GeneralNames
import org.bouncycastle.asn1.x509.KeyUsage
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.junit.BeforeClass
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Security
import java.security.cert.X509Certificate
import java.security.cert.TrustAnchor
import java.util.Date

class SmimeTrustServiceTest {

    companion object {
        private lateinit var ca: X509Certificate
        private lateinit var leaf: X509Certificate

        @BeforeClass
        @JvmStatic
        fun createCertificates() {
            if (Security.getProvider("BC") == null) Security.addProvider(BouncyCastleProvider())
            val caPair = keyPair()
            val leafPair = keyPair()
            val now = System.currentTimeMillis()
            val caName = X500Name("CN=JAEC Test CA")
            val caBuilder = JcaX509v3CertificateBuilder(
                caName, BigInteger.ONE, Date(now - 1000), Date(now + 86_400_000),
                caName, caPair.public
            )
            caBuilder.addExtension(Extension.basicConstraints, true, BasicConstraints(true))
            caBuilder.addExtension(
                Extension.keyUsage, true,
                KeyUsage(KeyUsage.keyCertSign or KeyUsage.cRLSign)
            )
            val caSigner = JcaContentSignerBuilder("SHA256withRSA").setProvider("BC").build(caPair.private)
            ca = JcaX509CertificateConverter().getCertificate(caBuilder.build(caSigner))

            val leafName = X500Name("CN=Test User,emailAddress=test@example.com")
            val leafBuilder = JcaX509v3CertificateBuilder(
                caName, BigInteger.TWO, Date(now - 1000), Date(now + 86_400_000),
                leafName, leafPair.public
            )
            leafBuilder.addExtension(Extension.basicConstraints, true, BasicConstraints(false))
            leafBuilder.addExtension(Extension.keyUsage, true, KeyUsage(KeyUsage.digitalSignature))
            leafBuilder.addExtension(
                Extension.subjectAlternativeName, false,
                GeneralNames(GeneralName(GeneralName.rfc822Name, "test@example.com"))
            )
            val leafSigner = JcaContentSignerBuilder("SHA256withRSA").setProvider("BC").build(caPair.private)
            leaf = JcaX509CertificateConverter().getCertificate(leafBuilder.build(leafSigner))
        }

        private fun keyPair(): KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    }

    @Test
    fun validCaChainIsAccepted() {
        assertTrue(
            SmimeTrustService.validateChain(
                leaf,
                listOf(leaf, ca),
                setOf(TrustAnchor(ca, null)),
                Date()
            )
        )
    }

    @Test
    fun unknownCaIsRejected() {
        val otherCa = createSelfSignedCa()
        assertFalse(
            SmimeTrustService.validateChain(
                leaf,
                listOf(leaf, ca),
                setOf(TrustAnchor(otherCa, null)),
                Date()
            )
        )
    }

    @Test
    fun selfSignedPinCanBeTrustedWithoutRevocationEndpoints() {
        val context = mock(Context::class.java)
        val preferences = mock(SharedPreferences::class.java)
        `when`(context.getSharedPreferences(anyString(), anyInt())).thenReturn(preferences)
        `when`(preferences.all).thenReturn(emptyMap())
        val signer = mock(SignerInformation::class.java)
        `when`(signer.signedAttributes).thenReturn(null)
        val certificate = createSelfSignedCa()

        assertEquals(
            "TRUSTED",
            SmimeTrustService.evaluate(context, certificate, listOf(certificate), signer, certificate)
        )
    }

    @Test
    fun unpinnedSelfSignedCertificateIsNotTrusted() {
        val context = mock(Context::class.java)
        val preferences = mock(SharedPreferences::class.java)
        `when`(context.getSharedPreferences(anyString(), anyInt())).thenReturn(preferences)
        `when`(preferences.all).thenReturn(emptyMap())
        val signer = mock(SignerInformation::class.java)
        `when`(signer.signedAttributes).thenReturn(null)
        val certificate = createSelfSignedCa()

        assertEquals(
            "VERIFIED",
            SmimeTrustService.evaluate(context, certificate, listOf(certificate), signer, null)
        )
    }

    private fun createSelfSignedCa(): X509Certificate {
        val pair = keyPair()
        val name = X500Name("CN=Other CA")
        val now = System.currentTimeMillis()
        val builder = JcaX509v3CertificateBuilder(
            name, BigInteger.ONE, Date(now - 1000), Date(now + 86_400_000), name, pair.public
        )
        builder.addExtension(Extension.basicConstraints, true, BasicConstraints(true))
        val signer = JcaContentSignerBuilder("SHA256withRSA").setProvider("BC").build(pair.private)
        return JcaX509CertificateConverter().getCertificate(builder.build(signer))
    }
}

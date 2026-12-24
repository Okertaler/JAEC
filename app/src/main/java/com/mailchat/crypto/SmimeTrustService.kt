package com.mailchat.crypto

import android.content.Context
import org.bouncycastle.asn1.cms.CMSAttributes
import org.bouncycastle.asn1.cms.ContentInfo
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers
import org.bouncycastle.asn1.cms.Time
import org.bouncycastle.asn1.x509.AccessDescription
import org.bouncycastle.asn1.x509.AuthorityInformationAccess
import org.bouncycastle.asn1.x509.CRLDistPoint
import org.bouncycastle.asn1.x509.GeneralName
import org.bouncycastle.asn1.x509.GeneralNames
import org.bouncycastle.asn1.x509.X509ObjectIdentifiers
import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509CertificateHolder
import org.bouncycastle.cert.ocsp.BasicOCSPResp
import org.bouncycastle.cert.ocsp.CertificateID
import org.bouncycastle.cert.ocsp.CertificateStatus
import org.bouncycastle.cert.ocsp.OCSPReqBuilder
import org.bouncycastle.cert.ocsp.OCSPResp
import org.bouncycastle.cert.ocsp.RevokedStatus
import org.bouncycastle.cert.ocsp.UnknownStatus
import org.bouncycastle.cms.SignerInformation
import org.bouncycastle.cms.jcajce.JcaSignerInfoVerifierBuilder
import org.bouncycastle.operator.DefaultDigestAlgorithmIdentifierFinder
import org.bouncycastle.operator.jcajce.JcaContentVerifierProviderBuilder
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder
import org.bouncycastle.tsp.TimeStampToken
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.security.KeyStore
import java.security.cert.CertPathBuilder
import java.security.cert.CertStore
import java.security.cert.CollectionCertStoreParameters
import java.security.cert.PKIXBuilderParameters
import java.security.cert.TrustAnchor
import java.security.cert.X509CRL
import java.security.cert.X509CertSelector
import java.security.cert.X509Certificate
import java.util.Collections
import java.util.Date
import javax.net.ssl.HttpsURLConnection

/** Certificate-chain, signing-time, timestamp and revocation checks for S/MIME signatures. */
object SmimeTrustService {

    enum class Revocation { GOOD, REVOKED, UNKNOWN, NOT_AVAILABLE }

    /**
     * Returns TRUSTED only for a valid chain or explicit pin plus sufficient revocation evidence.
     * A cryptographically valid signature without those checks remains VERIFIED.
     */
    fun evaluate(
        context: Context,
        certificate: X509Certificate,
        chain: List<X509Certificate>,
        signer: SignerInformation,
        pinnedCertificate: X509Certificate?
    ): String {
        return try {
            val anchors = trustAnchors(context, pinnedCertificate)
            val signingTime = signingTime(signer.signedAttributes)
            val timestamp = timestamp(signer.signedAttributes)
            val timestampTime = timestamp?.let { validateTimestamp(it, signer, anchors) }
                ?.timeStampInfo?.genTime
            val validationTime = timestampTime ?: signingTime ?: Date()
            certificate.checkValidity(validationTime)
            chain.forEach { it.checkValidity(validationTime) }

            val pinned = pinnedCertificate != null &&
                SmimeKeyService.fingerprint(pinnedCertificate) == SmimeKeyService.fingerprint(certificate)
            val chainValid = validateChain(certificate, chain, anchors, validationTime)
            val revocation = checkRevocation(context, certificate, chain, validationTime)
            if (revocation == Revocation.REVOKED) return "INVALID"
            val selfSignedPin = pinned && certificate.issuerX500Principal == certificate.subjectX500Principal
            val revocationSufficient = when (revocation) {
                Revocation.GOOD -> true
                Revocation.NOT_AVAILABLE -> selfSignedPin
                Revocation.REVOKED, Revocation.UNKNOWN -> false
            }
            if ((chainValid || pinned) && revocationSufficient) "TRUSTED" else "VERIFIED"
        } catch (_: java.security.cert.CertificateExpiredException) {
            "INVALID"
        } catch (_: java.security.cert.CertificateNotYetValidException) {
            "INVALID"
        } catch (_: Exception) {
            // A malformed chain or an unavailable revocation service must not become trusted.
            "VERIFIED"
        }
    }

    /** PKIX path validation with revocation handled separately by [checkRevocation]. */
    fun validateChain(
        leaf: X509Certificate,
        chain: List<X509Certificate>,
        anchors: Set<TrustAnchor>,
        validationTime: Date
    ): Boolean {
        if (anchors.isEmpty()) return false
        return try {
            val selector = X509CertSelector().apply { certificate = leaf }
            val parameters = PKIXBuilderParameters(anchors, selector).apply {
                date = validationTime
                isRevocationEnabled = false
                addCertStore(
                    CertStore.getInstance(
                        "Collection", CollectionCertStoreParameters(chain)
                    )
                )
            }
            CertPathBuilder.getInstance("PKIX").build(parameters)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun trustAnchors(context: Context, pinned: X509Certificate?): Set<TrustAnchor> {
        val result = linkedSetOf<TrustAnchor>()
        SmimeKeyService.getTrustedCaCertificates(context).forEach { result.add(TrustAnchor(it, null)) }
        systemTrustAnchors().forEach { result.add(it) }
        pinned?.let { result.add(TrustAnchor(it, null)) }
        return result
    }

    private fun systemTrustAnchors(): Set<TrustAnchor> = try {
        val store = KeyStore.getInstance("AndroidCAStore").apply { load(null) }
        Collections.list(store.aliases()).mapNotNull { alias ->
            val certificate = store.getCertificate(alias) as? X509Certificate ?: return@mapNotNull null
            TrustAnchor(certificate, null)
        }.toSet()
    } catch (_: Exception) {
        emptySet()
    }

    private fun signingTime(attributes: org.bouncycastle.asn1.cms.AttributeTable?): Date? {
        val attribute = attributes?.get(CMSAttributes.signingTime) ?: return null
        if (attribute.attrValues.size() == 0) return null
        return try {
            Time.getInstance(attribute.attrValues.getObjectAt(0)).date
        } catch (_: Exception) {
            null
        }
    }

    private fun timestamp(attributes: org.bouncycastle.asn1.cms.AttributeTable?): TimeStampToken? {
        val attribute = attributes?.get(PKCSObjectIdentifiers.id_aa_signatureTimeStampToken)
            ?: return null
        for (index in 0 until attribute.attrValues.size()) {
            val value = attribute.attrValues.getObjectAt(index)
            val token = when (value) {
                is TimeStampToken -> value
                is ContentInfo -> runCatching { TimeStampToken(value) }.getOrNull()
                else -> runCatching { TimeStampToken(ContentInfo.getInstance(value)) }.getOrNull()
            }
            if (token != null) return token
        }
        return null
    }

    /** Verifies the TSA signature, message imprint and TSA certificate path. */
    private fun validateTimestamp(
        token: TimeStampToken,
        signer: SignerInformation,
        anchors: Set<TrustAnchor>
    ): TimeStampToken? {
        return try {
            val digestProvider = JcaDigestCalculatorProviderBuilder().setProvider("BC").build()
            val signedData = token.toCMSSignedData()
            val timestampSigner = signedData.signerInfos.signers.firstOrNull { it.sid == token.sid }
                ?: return null
            val holder = signedData.certificates.getMatches(null)
                .filterIsInstance<X509CertificateHolder>()
                .firstOrNull {
                    it.serialNumber == timestampSigner.sid.serialNumber &&
                        it.subject == timestampSigner.sid.issuer
                } ?: return null
            val verifier = JcaSignerInfoVerifierBuilder(digestProvider).setProvider("BC").build(holder)
            token.validate(verifier)

            val algorithm = DefaultDigestAlgorithmIdentifierFinder()
                .find(token.timeStampInfo.messageImprintAlgOID)
            val calculator = digestProvider.get(algorithm)
            calculator.outputStream.use { it.write(signer.encodedSignedAttributes) }
            if (!token.timeStampInfo.messageImprintDigest.contentEquals(calculator.digest)) return null

            val tsaCertificate = JcaX509CertificateConverter().getCertificate(holder)
            val chain = signedData.certificates.getMatches(null).mapNotNull { item ->
                (item as? X509CertificateHolder)?.let {
                    runCatching { JcaX509CertificateConverter().getCertificate(it) }.getOrNull()
                }
            }
            if (!validateChain(tsaCertificate, chain, anchors, token.timeStampInfo.genTime)) return null
            token
        } catch (_: Exception) {
            null
        }
    }

    private fun checkRevocation(
        context: Context,
        certificate: X509Certificate,
        chain: List<X509Certificate>,
        validationTime: Date
    ): Revocation {
        val ocspUrls = ocspUrls(certificate)
        for (url in ocspUrls) {
            val result = checkOcsp(context, certificate, chain, url, validationTime)
            if (result != Revocation.UNKNOWN) return result
        }
        val crlUrls = crlUrls(certificate)
        for (url in crlUrls) {
            val result = checkCrl(certificate, chain, url, validationTime)
            if (result != Revocation.UNKNOWN) return result
        }
        return if (ocspUrls.isEmpty() && crlUrls.isEmpty()) Revocation.NOT_AVAILABLE else Revocation.UNKNOWN
    }

    private fun checkOcsp(
        context: Context,
        certificate: X509Certificate,
        chain: List<X509Certificate>,
        url: String,
        validationTime: Date
    ): Revocation {
        var connection: HttpsURLConnection? = null
        return try {
            val issuer = issuer(certificate, chain) ?: return Revocation.UNKNOWN
            val digestProvider = JcaDigestCalculatorProviderBuilder().setProvider("BC").build()
            val certificateId = CertificateID(
                digestProvider.get(CertificateID.HASH_SHA1),
                JcaX509CertificateHolder(issuer),
                certificate.serialNumber
            )
            val request = OCSPReqBuilder().addRequest(certificateId).build().encoded
            val activeConnection = openHttps(url) ?: return Revocation.UNKNOWN
            connection = activeConnection
            activeConnection.requestMethod = "POST"
            activeConnection.doOutput = true
            activeConnection.setRequestProperty("Content-Type", "application/ocsp-request")
            activeConnection.setRequestProperty("Accept", "application/ocsp-response")
            activeConnection.outputStream.use { it.write(request) }
            if (activeConnection.responseCode != 200) return Revocation.UNKNOWN
            val response = activeConnection.inputStream.use { OCSPResp(readLimited(it)) }
            if (response.status != OCSPResp.SUCCESSFUL) return Revocation.UNKNOWN
            val basic = response.responseObject as? BasicOCSPResp ?: return Revocation.UNKNOWN
            val responders = basic.certs.mapNotNull { holder ->
                runCatching { JcaX509CertificateConverter().getCertificate(holder) }.getOrNull()
            }
            val trustedResponder = responders.any { responder ->
                validateChain(responder, responders, trustAnchors(context, null), validationTime) &&
                    runCatching {
                        basic.isSignatureValid(
                            JcaContentVerifierProviderBuilder().setProvider("BC").build(responder)
                        )
                    }.getOrDefault(false)
            }
            if (!trustedResponder) return Revocation.UNKNOWN
            val single = basic.responses.firstOrNull { it.certID == certificateId } ?: return Revocation.UNKNOWN
            if (single.thisUpdate != null && validationTime.before(single.thisUpdate)) return Revocation.UNKNOWN
            if (single.nextUpdate != null && validationTime.after(single.nextUpdate)) return Revocation.UNKNOWN
            val status = single.certStatus
            when {
                status == null -> Revocation.GOOD
                status == CertificateStatus.GOOD -> Revocation.GOOD
                status is RevokedStatus -> Revocation.REVOKED
                status is UnknownStatus -> Revocation.UNKNOWN
                else -> Revocation.UNKNOWN
            }
        } catch (_: Exception) {
            Revocation.UNKNOWN
        } finally {
            connection?.disconnect()
        }
    }

    private fun checkCrl(
        certificate: X509Certificate,
        chain: List<X509Certificate>,
        url: String,
        validationTime: Date
    ): Revocation {
        var connection: HttpsURLConnection? = null
        return try {
            val issuer = issuer(certificate, chain) ?: return Revocation.UNKNOWN
            val activeConnection = openHttps(url) ?: return Revocation.UNKNOWN
            connection = activeConnection
            activeConnection.requestMethod = "GET"
            activeConnection.setRequestProperty("Accept", "application/pkix-crl, application/x-pkcs7-crl")
            if (activeConnection.responseCode != 200) return Revocation.UNKNOWN
            val crl = activeConnection.inputStream.use { input ->
                java.security.cert.CertificateFactory.getInstance("X.509")
                    .generateCRL(ByteArrayInputStream(readLimited(input))) as X509CRL
            }
            if (crl.issuerX500Principal != certificate.issuerX500Principal) return Revocation.UNKNOWN
            crl.verify(issuer.publicKey)
            if (crl.thisUpdate != null && validationTime.before(crl.thisUpdate)) return Revocation.UNKNOWN
            if (crl.nextUpdate != null && validationTime.after(crl.nextUpdate)) return Revocation.UNKNOWN
            if (crl.isRevoked(certificate)) Revocation.REVOKED else Revocation.GOOD
        } catch (_: Exception) {
            Revocation.UNKNOWN
        } finally {
            connection?.disconnect()
        }
    }

    private fun issuer(certificate: X509Certificate, chain: List<X509Certificate>): X509Certificate? {
        return chain.firstOrNull { candidate ->
            candidate.subjectX500Principal == certificate.issuerX500Principal &&
                runCatching { certificate.verify(candidate.publicKey); true }.getOrDefault(false)
        }
    }

    private fun ocspUrls(certificate: X509Certificate): List<String> {
        val extensions = runCatching { JcaX509CertificateHolder(certificate).extensions }.getOrNull()
            ?: return emptyList()
        val access = AuthorityInformationAccess.fromExtensions(extensions) ?: return emptyList()
        return access.accessDescriptions.mapNotNull { description: AccessDescription ->
            if (description.accessMethod != X509ObjectIdentifiers.id_ad_ocsp) return@mapNotNull null
            uri(description.accessLocation)
        }
    }

    private fun crlUrls(certificate: X509Certificate): List<String> {
        val extensions = runCatching { JcaX509CertificateHolder(certificate).extensions }.getOrNull()
            ?: return emptyList()
        val distribution = CRLDistPoint.fromExtensions(extensions) ?: return emptyList()
        return distribution.distributionPoints.mapNotNull { point ->
            val names = point.distributionPoint?.name as? GeneralNames ?: return@mapNotNull null
            names.names.firstOrNull { it.tagNo == GeneralName.uniformResourceIdentifier }
                ?.let { uri(it) }
        }
    }

    private fun uri(name: GeneralName?): String? {
        if (name == null || name.tagNo != GeneralName.uniformResourceIdentifier) return null
        val value = name.name?.toString().orEmpty()
        return value.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }
    }

    /** Opens a redirect-free HTTPS connection with hostname verification and short timeouts. */
    private fun openHttps(rawUrl: String): HttpsURLConnection? {
        return try {
            val uri = URI(rawUrl)
            if (uri.scheme?.lowercase() != "https" || uri.host == null || uri.userInfo != null ||
                uri.query != null || uri.fragment != null
            ) return null
            (uri.toURL().openConnection() as? HttpsURLConnection)?.apply {
                connectTimeout = 5000
                readTimeout = 5000
                instanceFollowRedirects = false
                hostnameVerifier = HttpsURLConnection.getDefaultHostnameVerifier()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readLimited(input: InputStream, maximum: Int = 1_000_000): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > maximum) throw IOException("Revocation response too large")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}

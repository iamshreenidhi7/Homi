package com.homi.voice.application;

import com.homi.common.error.ErrorCode;
import com.homi.common.error.HomiException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.security.cert.CertPathValidator;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.PKIXParameters;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.util.Base64;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Proves that a request was signed by Amazon, as the Alexa Skills Kit requires (API.md §11.3):
 * the certificate address, the chain up to a trusted root, the certificate's name and dates, and
 * the signature over the exact raw body. Amazon requires {@code 400} for every failure.
 */
@Component
class AlexaSignatureVerifier {

    private static final Logger log = LoggerFactory.getLogger(AlexaSignatureVerifier.class);
    private static final String CERTIFICATE_HOST = "s3.amazonaws.com";
    private static final String CERTIFICATE_PATH = "/echo.api/";
    private static final String SIGNER_NAME = "echo-api.amazon.com";
    private static final int DNS_NAME = 2;
    /** Amazon uses one address at a time; the limit only stops made-up ones from filling memory. */
    private static final int MAX_CACHED_CHAINS = 10;

    private final AlexaCertificateSource source;
    private final AlexaConfig.AlexaTrust trust;
    private final Clock clock;
    private final Map<URI, List<X509Certificate>> chains = new ConcurrentHashMap<>();

    AlexaSignatureVerifier(AlexaCertificateSource source, AlexaConfig.AlexaTrust trust, Clock clock) {
        this.source = source;
        this.trust = trust;
        this.clock = clock;
    }

    void verify(byte[] body, String certificateChainUrl, String signature) {
        if (certificateChainUrl == null || signature == null) {
            throw rejected("missing signature headers");
        }
        URI url = certificateUrl(certificateChainUrl);
        List<X509Certificate> chain = chains.get(url);
        boolean cached = chain != null;
        try {
            if (!cached) {
                chain = parse(source.fetch(url));
            }
            requireTrusted(chain);
            Signature check = Signature.getInstance("SHA256withRSA");
            check.initVerify(chain.getFirst());
            check.update(body);
            if (!check.verify(Base64.getDecoder().decode(signature))) {
                throw rejected("wrong signature");
            }
        } catch (IOException unreachable) {
            log.warn("Alexa signing certificate could not be downloaded: {}", unreachable.toString());
            throw new HomiException(ErrorCode.SERVICE_UNAVAILABLE, null);
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            chains.remove(url);
            throw rejected(invalid.getClass().getSimpleName());
        }
        if (!cached) {
            if (chains.size() >= MAX_CACHED_CHAINS) {
                chains.clear();
            }
            chains.put(url, chain);
        }
    }

    /** Only {@code https://s3.amazonaws.com/echo.api/…}; anything else is never contacted. */
    static URI certificateUrl(String value) {
        URI url;
        try {
            url = URI.create(value).normalize();
        } catch (IllegalArgumentException malformed) {
            throw rejected("malformed certificate address");
        }
        boolean isAmazon = "https".equalsIgnoreCase(url.getScheme())
                && CERTIFICATE_HOST.equalsIgnoreCase(url.getHost())
                && url.getUserInfo() == null
                && (url.getPort() == -1 || url.getPort() == 443)
                && url.getPath() != null && url.getPath().startsWith(CERTIFICATE_PATH);
        if (!isAmazon) {
            throw rejected("certificate address is not Amazon's");
        }
        return url;
    }

    private static List<X509Certificate> parse(byte[] pem) throws CertificateException {
        Collection<? extends Certificate> certificates =
                CertificateFactory.getInstance("X.509").generateCertificates(new ByteArrayInputStream(pem));
        if (certificates.isEmpty()) {
            throw new CertificateException("Empty chain");
        }
        return certificates.stream().map(X509Certificate.class::cast).toList();
    }

    private void requireTrusted(List<X509Certificate> chain) throws GeneralSecurityException {
        X509Certificate signer = chain.getFirst();
        Date now = Date.from(clock.instant());
        signer.checkValidity(now);
        Collection<List<?>> names = signer.getSubjectAlternativeNames();
        if (names == null || names.stream().noneMatch(name ->
                name.get(0).equals(DNS_NAME) && SIGNER_NAME.equalsIgnoreCase(String.valueOf(name.get(1))))) {
            throw new CertificateException("Not Amazon's signing certificate");
        }
        // A root sent along proves nothing: the path must end in one we already trust
        List<X509Certificate> path = chain.stream()
                .filter(certificate -> !certificate.getSubjectX500Principal().equals(certificate.getIssuerX500Principal()))
                .toList();
        PKIXParameters parameters = new PKIXParameters(trust.roots());
        parameters.setRevocationEnabled(false);
        parameters.setDate(now);
        CertPathValidator.getInstance("PKIX")
                .validate(CertificateFactory.getInstance("X.509").generateCertPath(path), parameters);
        if (path.isEmpty() || !path.getFirst().equals(signer)) {
            throw new CertificateException("Self-signed certificate");
        }
    }

    private static HomiException rejected(String reason) {
        log.warn("Alexa request rejected: {}", reason);
        return new HomiException(ErrorCode.VALIDATION_FAILED, "This request isn't valid.");
    }
}

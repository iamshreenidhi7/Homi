package com.homi.voice.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homi.common.error.ErrorCode;
import com.homi.common.error.HomiException;
import com.homi.support.MutableClock;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** API.md §11.3: only requests signed by Amazon are accepted. */
class AlexaSignatureVerifierTest {

    private static final byte[] BODY = "{\"version\":\"1.0\"}".getBytes(StandardCharsets.UTF_8);
    private static AlexaTestSigner signer;

    private final AtomicInteger downloads = new AtomicInteger();
    private MutableClock clock;

    @BeforeAll
    static void createKeys() {
        signer = new AlexaTestSigner();
    }

    @BeforeEach
    void resetClock() {
        clock = new MutableClock(Instant.parse("2026-12-10T08:00:00Z"));
    }

    @Test
    void acceptsAGenuineSignatureAndDownloadsTheCertificateOnce() throws Exception {
        AlexaSignatureVerifier verifier = verifier("amazon", "root");

        verifier.verify(BODY, AlexaTestSigner.CHAIN_URL, signer.sign("amazon", BODY));
        verifier.verify(BODY, AlexaTestSigner.CHAIN_URL, signer.sign("amazon", BODY));

        assertThat(downloads).hasValue(1);
    }

    @Test
    void rejectsAChangedBodyAndMissingOrMalformedSignatures() throws Exception {
        AlexaSignatureVerifier verifier = verifier("amazon", "root");
        String signature = signer.sign("amazon", BODY);

        assertRejected(verifier, "{\"version\":\"2.0\"}".getBytes(StandardCharsets.UTF_8), signature);
        assertRejected(verifier, BODY, null);
        assertRejected(verifier, BODY, "not base64!");
        assertRejected(verifier, BODY, signer.sign("stranger", BODY));
    }

    @Test
    void rejectsACertificateForAnotherName() throws Exception {
        assertRejected(verifier("stranger", "root"), BODY, signer.sign("stranger", BODY));
    }

    @Test
    void rejectsAChainThatEndsInAnUntrustedRoot() throws Exception {
        assertRejected(verifier("amazon", "other"), BODY, signer.sign("amazon", BODY));
    }

    @Test
    void rejectsAnExpiredCertificateEvenWhenItWasCached() throws Exception {
        AlexaSignatureVerifier verifier = verifier("amazon", "root");
        verifier.verify(BODY, AlexaTestSigner.CHAIN_URL, signer.sign("amazon", BODY));

        clock.advance(Duration.ofDays(400));

        assertRejected(verifier, BODY, signer.sign("amazon", BODY));
    }

    @Test
    void asksToTryAgainWhenTheCertificateCannotBeDownloaded() throws Exception {
        AlexaSignatureVerifier verifier = new AlexaSignatureVerifier(url -> {
            throw new IOException("offline");
        }, signer.trust("root"), clock);

        assertThatThrownBy(() -> verifier.verify(BODY, AlexaTestSigner.CHAIN_URL, "AAAA"))
                .isInstanceOfSatisfying(HomiException.class,
                        failure -> assertThat(failure.code()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://s3.amazonaws.com/echo.api/cert.pem",
            "https://example.com/echo.api/cert.pem",
            "https://s3.amazonaws.com.example.com/echo.api/cert.pem",
            "https://s3.amazonaws.com@example.com/echo.api/cert.pem",
            "https://s3.amazonaws.com/EcHo.aPi/cert.pem",
            "https://s3.amazonaws.com/echo.api/../other/cert.pem",
            "https://s3.amazonaws.com:563/echo.api/cert.pem",
            "not a url"})
    void neverContactsAnAddressThatIsNotAmazons(String url) throws Exception {
        AlexaSignatureVerifier verifier = verifier("amazon", "root");
        String signature = signer.sign("amazon", BODY);

        assertThatThrownBy(() -> verifier.verify(BODY, url, signature)).isInstanceOf(HomiException.class);

        assertThat(downloads).hasValue(0);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://s3.amazonaws.com/echo.api/cert.pem",
            "HTTPS://S3.amazonaws.com:443/echo.api/cert.pem",
            "https://s3.amazonaws.com/echo.api/../echo.api/cert.pem"})
    void allowsAmazonsAddressForms(String url) {
        assertThat(AlexaSignatureVerifier.certificateUrl(url).getPath()).isEqualTo("/echo.api/cert.pem");
    }

    private AlexaSignatureVerifier verifier(String chain, String trustedRoot) throws Exception {
        return new AlexaSignatureVerifier(url -> {
            downloads.incrementAndGet();
            return signer.chain(chain);
        }, signer.trust(trustedRoot), clock);
    }

    private static void assertRejected(AlexaSignatureVerifier verifier, byte[] body, String signature) {
        assertThatThrownBy(() -> verifier.verify(body, AlexaTestSigner.CHAIN_URL, signature))
                .isInstanceOfSatisfying(HomiException.class,
                        failure -> assertThat(failure.code()).isEqualTo(ErrorCode.VALIDATION_FAILED));
    }
}

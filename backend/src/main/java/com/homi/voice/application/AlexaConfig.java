package com.homi.voice.application;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.TrustAnchor;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adapters of the voice module: Amazon's certificate host and the platform's trusted root certificates. */
@Configuration
@EnableConfigurationProperties(AlexaProperties.class)
class AlexaConfig {

    /** Alexa waits about 8 seconds for an answer. */
    private static final int TIMEOUT_MS = 3_000;
    private static final int MAX_CHAIN_BYTES = 64 * 1024;

    @Bean
    AlexaCertificateSource alexaCertificateSource() {
        return url -> {
            HttpURLConnection connection = (HttpURLConnection) url.toURL().openConnection();
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setInstanceFollowRedirects(false);
            try (InputStream body = connection.getInputStream()) {
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    throw new IOException("Unexpected status " + connection.getResponseCode());
                }
                return body.readNBytes(MAX_CHAIN_BYTES);
            } finally {
                connection.disconnect();
            }
        };
    }

    @Bean
    AlexaTrust alexaTrust() throws GeneralSecurityException {
        TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        factory.init((KeyStore) null);
        return new AlexaTrust(Arrays.stream(factory.getTrustManagers())
                .filter(X509TrustManager.class::isInstance)
                .flatMap(manager -> Arrays.stream(((X509TrustManager) manager).getAcceptedIssuers()))
                .map(certificate -> new TrustAnchor(certificate, null))
                .collect(Collectors.toUnmodifiableSet()));
    }

    /** Root certificates that Amazon's signing chain may end in. */
    record AlexaTrust(Set<TrustAnchor> roots) {
    }
}

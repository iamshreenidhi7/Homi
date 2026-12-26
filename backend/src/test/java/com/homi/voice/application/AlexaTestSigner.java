package com.homi.voice.application;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.Certificate;
import java.security.cert.TrustAnchor;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;

/**
 * Signs requests like Amazon does, with a throwaway certificate authority. The keys are made by the
 * JDK's keytool in a temporary folder on each run, so no private key is ever in the repository.
 */
final class AlexaTestSigner {

    static final String CHAIN_URL = "https://s3.amazonaws.com/echo.api/echo-api-cert-test.pem";
    private static final String PASSWORD = "test-only";

    private final Path folder;
    private final KeyStore keys;

    AlexaTestSigner() {
        try {
            folder = Files.createTempDirectory("homi-alexa-test");
            newKey("root", "CN=Test Root", "-ext", "bc:c");
            newKey("other", "CN=Other Root", "-ext", "bc:c");
            signedByRoot("amazon", "echo-api.amazon.com");
            signedByRoot("stranger", "example.com");
            keys = KeyStore.getInstance("PKCS12");
            try (InputStream in = Files.newInputStream(folder.resolve("keys.p12"))) {
                keys.load(in, PASSWORD.toCharArray());
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException(failure);
        }
    }

    AlexaConfig.AlexaTrust trust(String root) throws GeneralSecurityException {
        return new AlexaConfig.AlexaTrust(Set.of(new TrustAnchor((X509Certificate) keys.getCertificate(root), null)));
    }

    /** PEM chain of {@code alias}, signer first, root included. */
    byte[] chain(String alias) {
        try {
            StringBuilder pem = new StringBuilder();
            for (Certificate certificate : keys.getCertificateChain(alias)) {
                pem.append("-----BEGIN CERTIFICATE-----\n")
                        .append(Base64.getMimeEncoder().encodeToString(certificate.getEncoded()))
                        .append("\n-----END CERTIFICATE-----\n");
            }
            return pem.toString().getBytes(StandardCharsets.US_ASCII);
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException(failure);
        }
    }

    String sign(String alias, byte[] body) throws GeneralSecurityException {
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign((PrivateKey) keys.getKey(alias, PASSWORD.toCharArray()));
        signature.update(body);
        return Base64.getEncoder().encodeToString(signature.sign());
    }

    private void signedByRoot(String alias, String dnsName) throws IOException {
        newKey(alias, "CN=" + dnsName);
        keytool("-certreq", "-alias", alias, "-file", alias + ".csr");
        keytool("-gencert", "-alias", "root", "-infile", alias + ".csr", "-outfile", alias + ".crt",
                "-startdate", "2026/12/01", "-validity", "365", "-ext", "san=dns:" + dnsName);
        keytool("-importcert", "-noprompt", "-alias", alias, "-file", alias + ".crt");
    }

    private void newKey(String alias, String name, String... extra) throws IOException {
        List<String> arguments = new ArrayList<>(List.of("-genkeypair", "-alias", alias, "-dname", name, "-keyalg",
                "RSA", "-keysize", "2048", "-startdate", "2026/12/01", "-validity", "3650"));
        arguments.addAll(List.of(extra));
        keytool(arguments.toArray(String[]::new));
    }

    private void keytool(String... arguments) throws IOException {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "keytool").toString());
        command.addAll(List.of(arguments));
        command.addAll(List.of("-keystore", "keys.p12", "-storetype", "PKCS12", "-storepass", PASSWORD));
        Process process = new ProcessBuilder(command).directory(folder.toFile()).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes());
        try {
            if (process.waitFor() != 0) {
                throw new IllegalStateException("keytool failed: " + output);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }
}

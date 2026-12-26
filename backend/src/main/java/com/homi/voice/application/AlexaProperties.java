package com.homi.voice.application;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the Alexa skill from {@code homi.alexa.*} (API.md §13.1, ADR 0035). Everything is
 * optional; voice stays off until all four are set.
 *
 * @param redirectUris the exact addresses Amazon may receive an authorization code at
 */
@ConfigurationProperties("homi.alexa")
public record AlexaProperties(String skillId, String clientId, String clientSecret, List<String> redirectUris) {

    public AlexaProperties {
        redirectUris = redirectUris == null ? List.of()
                : redirectUris.stream().map(String::strip).filter(uri -> !uri.isEmpty()).toList();
    }

    public boolean isEnabled() {
        return hasText(skillId) && hasText(clientId) && hasText(clientSecret) && !redirectUris.isEmpty();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}

package com.homi.voice.application;

import com.homi.accounts.domain.events.PasswordChanged;
import com.homi.common.error.ErrorCode;
import com.homi.common.error.HomiException;
import com.homi.common.error.NotFoundException;
import com.homi.voice.domain.VoiceAccessToken;
import com.homi.voice.domain.VoiceAuthCode;
import com.homi.voice.domain.VoiceLink;
import com.homi.voice.domain.VoiceSecrets;
import com.homi.voice.persistence.VoiceAccessTokenRepository;
import com.homi.voice.persistence.VoiceAuthCodeRepository;
import com.homi.voice.persistence.VoiceLinkRepository;
import jakarta.annotation.Nullable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Alexa account linking: the OAuth 2.0 authorization code grant with HOMI as the authorization
 * server (ADR 0035). The tokens are opaque and only {@link #findUser} accepts them, so they
 * never work on the rest of the API.
 */
@Service
public class AlexaLinkService {

    static final Duration CODE_TTL = Duration.ofMinutes(5);
    static final Duration ACCESS_TOKEN_TTL = Duration.ofHours(1);
    private static final Logger log = LoggerFactory.getLogger(AlexaLinkService.class);

    private final AlexaProperties properties;
    private final VoiceAuthCodeRepository codes;
    private final VoiceLinkRepository links;
    private final VoiceAccessTokenRepository accessTokens;
    private final Clock clock;

    AlexaLinkService(AlexaProperties properties, VoiceAuthCodeRepository codes, VoiceLinkRepository links,
                     VoiceAccessTokenRepository accessTokens, Clock clock) {
        this.properties = properties;
        this.codes = codes;
        this.links = links;
        this.accessTokens = accessTokens;
        this.clock = clock;
    }

    /** @param available false while the server has no Alexa settings */
    public record AlexaStatus(boolean available, boolean linked, @Nullable Instant linkedAt) {
    }

    /** @param refreshToken null when an existing link was refreshed; Alexa keeps the one it has */
    public record IssuedTokens(String accessToken, String refreshToken, Duration expiresIn) {
    }

    @Transactional(readOnly = true)
    public AlexaStatus status(UUID userId) {
        Optional<Instant> linkedAt = links.findFirstByUserIdOrderByCreatedAtDesc(userId).map(VoiceLink::getCreatedAt);
        return new AlexaStatus(properties.isEnabled(), linkedAt.isPresent(), linkedAt.orElse(null));
    }

    /** The user allowed access: returns Amazon's address with a new code, for the browser to open. */
    @Transactional
    public String authorize(UUID userId, String clientId, String redirectUri, String state) {
        requireEnabled();
        if (!VoiceSecrets.matches(properties.clientId(), clientId) || !properties.redirectUris().contains(redirectUri)) {
            throw new HomiException(ErrorCode.VALIDATION_FAILED, "This link request isn't valid. Start again in the Alexa app.");
        }
        String code = VoiceSecrets.newValue();
        codes.save(new VoiceAuthCode(userId, VoiceSecrets.hash(code), redirectUri, clock.instant().plus(CODE_TTL)));
        return UriComponentsBuilder.fromUriString(redirectUri)
                .queryParam("state", "{state}").queryParam("code", "{code}")
                .encode().buildAndExpand(state, code).toUriString();
    }

    public boolean isClient(String clientId, String clientSecret) {
        return properties.isEnabled()
                && VoiceSecrets.matches(properties.clientId(), clientId)
                & VoiceSecrets.matches(properties.clientSecret(), clientSecret);
    }

    /** Empty when the code is unknown, expired, already used or was issued for another address. */
    @Transactional
    public Optional<IssuedTokens> exchangeCode(String code, String redirectUri) {
        Instant now = clock.instant();
        String hash = VoiceSecrets.hash(code);
        if (codes.consume(hash, now) == 0) {
            return Optional.empty();
        }
        return codes.findByCodeHash(hash)
                .filter(authCode -> authCode.getRedirectUri().equals(redirectUri))
                .map(authCode -> {
                    String refreshToken = VoiceSecrets.newValue();
                    VoiceLink link = links.save(
                            new VoiceLink(authCode.getUserId(), VoiceSecrets.hash(refreshToken), now));
                    log.info("Alexa linked for user {}", authCode.getUserId());
                    return issue(link, refreshToken);
                });
    }

    /** The refresh token is not rotated: Alexa may retry, and losing the answer would unlink the user. */
    @Transactional
    public Optional<IssuedTokens> refresh(String refreshToken) {
        return links.findByRefreshTokenHash(VoiceSecrets.hash(refreshToken)).map(link -> issue(link, null));
    }

    @Transactional(readOnly = true)
    public Optional<UUID> findUser(String accessToken) {
        return links.findUserIdByAccessToken(VoiceSecrets.hash(accessToken), clock.instant());
    }

    @Transactional
    public void unlink(UUID userId) {
        codes.deleteAllForUser(userId);
        if (links.deleteAllForUser(userId) > 0) {
            log.info("Alexa unlinked for user {}", userId);
        }
    }

    /** A new password ends every other way into the account, like the sessions. */
    @EventListener
    void onPasswordChanged(PasswordChanged event) {
        unlink(event.userId());
    }

    void requireEnabled() {
        if (!properties.isEnabled()) {
            throw new NotFoundException();
        }
    }

    private IssuedTokens issue(VoiceLink link, String refreshToken) {
        String accessToken = VoiceSecrets.newValue();
        links.flush();
        accessTokens.save(new VoiceAccessToken(link.getId(), VoiceSecrets.hash(accessToken),
                clock.instant().plus(ACCESS_TOKEN_TTL)));
        return new IssuedTokens(accessToken, refreshToken, ACCESS_TOKEN_TTL);
    }
}

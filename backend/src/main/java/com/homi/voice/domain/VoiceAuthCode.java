package com.homi.voice.domain;

import com.homi.common.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** DATABASE.md §4.13 {@code voice_auth_codes}: a single-use code Alexa exchanges for tokens. */
@Entity
@Table(name = "voice_auth_codes")
public class VoiceAuthCode extends AssignedIdEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "code_hash", nullable = false, updatable = false)
    private String codeHash;

    @Column(name = "redirect_uri", nullable = false, updatable = false)
    private String redirectUri;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    protected VoiceAuthCode() {
    }

    public VoiceAuthCode(UUID userId, String codeHash, String redirectUri, Instant expiresAt) {
        super(UUID.randomUUID());
        this.userId = userId;
        this.codeHash = codeHash;
        this.redirectUri = redirectUri;
        this.expiresAt = expiresAt;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getRedirectUri() {
        return redirectUri;
    }
}

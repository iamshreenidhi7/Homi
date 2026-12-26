package com.homi.voice.domain;

import com.homi.common.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** DATABASE.md §4.13 {@code voice_access_tokens}: a short-lived token, valid only for voice requests. */
@Entity
@Table(name = "voice_access_tokens")
public class VoiceAccessToken extends AssignedIdEntity {

    @Column(name = "link_id", nullable = false, updatable = false)
    private UUID linkId;

    @Column(name = "token_hash", nullable = false, updatable = false)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    protected VoiceAccessToken() {
    }

    public VoiceAccessToken(UUID linkId, String tokenHash, Instant expiresAt) {
        super(UUID.randomUUID());
        this.linkId = linkId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }
}

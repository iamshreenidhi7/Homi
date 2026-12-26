package com.homi.voice.domain;

import com.homi.common.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** DATABASE.md §4.13 {@code voice_links}: one Alexa account linked to a HOMI user. */
@Entity
@Table(name = "voice_links")
public class VoiceLink extends AssignedIdEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "refresh_token_hash", nullable = false, updatable = false)
    private String refreshTokenHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected VoiceLink() {
    }

    public VoiceLink(UUID userId, String refreshTokenHash, Instant createdAt) {
        super(UUID.randomUUID());
        this.userId = userId;
        this.refreshTokenHash = refreshTokenHash;
        this.createdAt = createdAt;
    }

    public UUID getUserId() {
        return userId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

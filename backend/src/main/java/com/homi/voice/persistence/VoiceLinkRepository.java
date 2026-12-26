package com.homi.voice.persistence;

import com.homi.voice.domain.VoiceLink;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VoiceLinkRepository extends JpaRepository<VoiceLink, UUID> {

    Optional<VoiceLink> findByRefreshTokenHash(String refreshTokenHash);

    Optional<VoiceLink> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);

    @Query("""
            select l.userId from VoiceLink l, VoiceAccessToken t
            where t.linkId = l.id and t.tokenHash = :tokenHash and t.expiresAt > :now""")
    Optional<UUID> findUserIdByAccessToken(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    /** Access tokens go with the link ({@code ON DELETE CASCADE}). */
    @Modifying
    @Query("delete from VoiceLink l where l.userId = :userId")
    int deleteAllForUser(@Param("userId") UUID userId);
}

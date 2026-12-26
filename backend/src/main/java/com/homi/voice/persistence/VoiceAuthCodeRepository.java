package com.homi.voice.persistence;

import com.homi.voice.domain.VoiceAuthCode;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VoiceAuthCodeRepository extends JpaRepository<VoiceAuthCode, UUID> {

    /** Marks a valid code used; returns 0 when it is unknown, expired or already used, also in a race. */
    @Modifying
    @Query("""
            update VoiceAuthCode c set c.usedAt = :now
            where c.codeHash = :codeHash and c.usedAt is null and c.expiresAt > :now""")
    int consume(@Param("codeHash") String codeHash, @Param("now") Instant now);

    Optional<VoiceAuthCode> findByCodeHash(String codeHash);

    @Modifying
    @Query("delete from VoiceAuthCode c where c.userId = :userId")
    void deleteAllForUser(@Param("userId") UUID userId);
}

package com.homi.voice.persistence;

import com.homi.voice.domain.VoiceAccessToken;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoiceAccessTokenRepository extends JpaRepository<VoiceAccessToken, UUID> {
}

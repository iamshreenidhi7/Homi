-- DATABASE.md §4.13 Alexa account linking (ADR 0035). Codes and tokens are stored only as SHA-256 hashes.
CREATE TABLE voice_auth_codes (
    id           uuid        PRIMARY KEY,
    user_id      uuid        NOT NULL,
    code_hash    text        NOT NULL,
    redirect_uri text        NOT NULL,
    expires_at   timestamptz NOT NULL,
    used_at      timestamptz,
    created_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_voice_auth_codes__user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_voice_auth_codes__code_hash UNIQUE (code_hash)
);

CREATE INDEX ix_voice_auth_codes__user_id ON voice_auth_codes (user_id);
CREATE INDEX ix_voice_auth_codes__expires_at ON voice_auth_codes (expires_at);

-- One row per linked Alexa account; deleting it unlinks and ends every access token.
CREATE TABLE voice_links (
    id                 uuid        PRIMARY KEY,
    user_id            uuid        NOT NULL,
    refresh_token_hash text        NOT NULL,
    created_at         timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_voice_links__user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_voice_links__refresh_token_hash UNIQUE (refresh_token_hash)
);

CREATE INDEX ix_voice_links__user_id ON voice_links (user_id);

CREATE TABLE voice_access_tokens (
    id         uuid        PRIMARY KEY,
    link_id    uuid        NOT NULL,
    token_hash text        NOT NULL,
    expires_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_voice_access_tokens__link_id FOREIGN KEY (link_id) REFERENCES voice_links (id) ON DELETE CASCADE,
    CONSTRAINT uq_voice_access_tokens__token_hash UNIQUE (token_hash)
);

CREATE INDEX ix_voice_access_tokens__link_id ON voice_access_tokens (link_id);
CREATE INDEX ix_voice_access_tokens__expires_at ON voice_access_tokens (expires_at);

-- Credential-like data is never readable by the team (DATABASE.md §10.1)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'homi_readonly') THEN
        REVOKE SELECT ON voice_auth_codes, voice_links, voice_access_tokens FROM homi_readonly;
    END IF;
END
$$;

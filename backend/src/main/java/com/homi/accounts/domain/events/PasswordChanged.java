package com.homi.accounts.domain.events;

import java.util.UUID;

/**
 * The user changed or reset their password (API.md §9.2). Published inside the transaction, so
 * modules that hold other ways into the account (voice links) can revoke them with the sessions.
 */
public record PasswordChanged(UUID userId) {
}

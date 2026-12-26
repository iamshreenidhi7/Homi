package com.homi.accounts.application;

import com.homi.accounts.domain.EmailAddresses;
import com.homi.accounts.domain.LoginLockout;
import com.homi.accounts.domain.PasswordResetToken;
import com.homi.accounts.domain.RefreshTokenValues;
import com.homi.accounts.domain.User;
import com.homi.accounts.domain.events.PasswordChanged;
import com.homi.accounts.persistence.PasswordResetTokenRepository;
import com.homi.accounts.persistence.RefreshTokenRepository;
import com.homi.accounts.persistence.UserRepository;
import com.homi.common.error.ErrorCode;
import com.homi.common.error.UnauthorizedException;
import com.homi.common.web.RateLimiter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Password reset by email (US-06, API.md §8.1, ADR 0012). */
@Service
public class PasswordResetService {

    /** API.md §12.1: 3 reset emails per account per hour; more are silently not sent. */
    static final int MAX_EMAILS_PER_HOUR = 3;
    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

    private final UserRepository users;
    private final PasswordResetTokenRepository resetTokens;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetMailer mailer;
    private final RateLimiter rateLimiter;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    PasswordResetService(UserRepository users, PasswordResetTokenRepository resetTokens,
                         RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder,
                         PasswordResetMailer mailer, RateLimiter rateLimiter,
                         ApplicationEventPublisher events, Clock clock) {
        this.users = users;
        this.resetTokens = resetTokens;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.mailer = mailer;
        this.rateLimiter = rateLimiter;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Emails a link if the account exists. Callers cannot tell whether it does. Not transactional:
     * the token is committed by the repository before the email is queued (INT-04).
     */
    public void request(String email) {
        Optional<User> found = users.findByEmail(EmailAddresses.normalise(email));
        if (found.isEmpty()) {
            return;
        }
        User user = found.get();
        if (!rateLimiter.tryAcquire("reset-email:" + user.getId(), MAX_EMAILS_PER_HOUR, Duration.ofHours(1)).allowed()) {
            log.info("Password reset email limit reached for user {}", user.getId());
            return;
        }
        String rawToken = RefreshTokenValues.newValue();
        resetTokens.save(new PasswordResetToken(user.getId(), RefreshTokenValues.hash(rawToken), clock.instant()));
        mailer.sendLink(user.getId(), user.getEmail(), rawToken);
    }

    /** Sets the new password, ends every session, clears a login lock and uses up the user's links. */
    @Transactional
    public void confirm(String rawToken, String newPassword) {
        AuthService.requireValidPassword("newPassword", newPassword);
        Instant now = clock.instant();
        PasswordResetToken token = resetTokens.findForUpdate(RefreshTokenValues.hash(rawToken))
                .filter(candidate -> candidate.isUsable(now))
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.RESET_TOKEN_INVALID));
        User user = users.findById(token.getUserId())
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.RESET_TOKEN_INVALID));
        user.changePassword(passwordEncoder.encode(newPassword), now);
        user.applyLockoutState(LoginLockout.cleared());
        resetTokens.markAllUsed(user.getId(), now);
        refreshTokens.revokeAllForUser(user.getId(), now);
        events.publishEvent(new PasswordChanged(user.getId()));
        log.info("Password reset for user {}", user.getId());
    }
}

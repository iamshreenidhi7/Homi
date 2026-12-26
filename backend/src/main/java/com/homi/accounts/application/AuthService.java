package com.homi.accounts.application;

import com.homi.accounts.domain.EmailAddresses;
import com.homi.accounts.domain.LoginLockout;
import com.homi.accounts.domain.PasswordRules;
import com.homi.accounts.domain.RefreshToken;
import com.homi.accounts.domain.RefreshTokenValues;
import com.homi.accounts.domain.User;
import com.homi.accounts.domain.events.PasswordChanged;
import com.homi.accounts.persistence.RefreshTokenRepository;
import com.homi.accounts.persistence.UserRepository;
import com.homi.common.error.AccountLockedException;
import com.homi.common.error.ConflictException;
import com.homi.common.error.ErrorCode;
import com.homi.common.error.UnauthorizedException;
import com.homi.common.error.ValidationException;
import com.homi.common.security.HouseholdContext;
import com.homi.common.security.JwtService;
import com.homi.common.security.SecurityProperties;
import com.homi.common.web.RateLimiter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sign up, login, refresh, logout and password change (API.md §8.1, ARCHITECTURE.md §9.2).
 * Password reset is in {@link PasswordResetService}.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MeService meService;
    private final RateLimiter rateLimiter;
    private final Duration refreshTokenTtl;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final byte[] successorKey;
    /** Compared against when the email is unknown, so both failure paths take similar time (ARCHITECTURE.md §9.2). */
    private final String unknownUserHash;

    AuthService(UserRepository users, RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder,
                JwtService jwtService, MeService meService, RateLimiter rateLimiter,
                SecurityProperties properties, ApplicationEventPublisher events, Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.meService = meService;
        this.rateLimiter = rateLimiter;
        this.refreshTokenTtl = properties.refreshTokenTtl();
        this.events = events;
        this.clock = clock;
        this.successorKey = Base64.getDecoder().decode(properties.jwtSecret().trim());
        this.unknownUserHash = passwordEncoder.encode(RefreshTokenValues.newValue());
    }

    /** US-01, FR-ACC-01: create the account and log the user in. */
    @Transactional
    public TokenPair signUp(String name, String email, String password) {
        requireValidPassword("password", password);
        String normalisedEmail = EmailAddresses.normalise(email);
        if (users.existsByEmail(normalisedEmail)) {
            throw new ConflictException(ErrorCode.EMAIL_TAKEN);
        }
        User user = new User(name, normalisedEmail, passwordEncoder.encode(password), clock.instant());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException concurrentSignUp) {
            throw new ConflictException(ErrorCode.EMAIL_TAKEN);
        }
        log.info("User signed up: {}", user.getId());
        return startSession(user);
    }

    /**
     * US-02, FR-ACC-02, FR-ACC-05. Failed attempts are committed even though the call fails, so
     * this method must not roll back on {@link UnauthorizedException}.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public TokenPair logIn(String email, String password) {
        String normalisedEmail = EmailAddresses.normalise(email);
        Optional<User> found = users.findByEmail(normalisedEmail);
        if (found.isEmpty()) {
            passwordEncoder.matches(password, unknownUserHash);
            rejectUnknownEmail(normalisedEmail);
        }
        User user = found.get();
        Instant now = clock.instant();
        LoginLockout.remainingLock(user.lockoutState(), now).ifPresent(remaining -> {
            throw new AccountLockedException(ceilSeconds(remaining));
        });
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            user.applyLockoutState(LoginLockout.afterFailure(user.lockoutState(), now));
            log.info("Failed login for user {}", user.getId());
            throw new UnauthorizedException(ErrorCode.INVALID_CREDENTIALS);
        }
        user.applyLockoutState(LoginLockout.cleared());
        return startSession(user);
    }

    /** Rotates a refresh token (ARCHITECTURE.md §9.1). Reusing a rotated token revokes its whole family. */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public TokenPair refresh(String rawRefreshToken) {
        if (rawRefreshToken == null) {
            throw new UnauthorizedException(ErrorCode.REFRESH_INVALID);
        }
        Instant now = clock.instant();
        RefreshToken presented = refreshTokens.findForUpdate(RefreshTokenValues.hash(rawRefreshToken))
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.REFRESH_INVALID));
        if (presented.isWithinGrace(now)) {
            return currentTokens(rawRefreshToken, now);
        }
        if (presented.wasRotated()) {
            refreshTokens.revokeFamily(presented.getFamilyId(), now);
            log.warn("Refresh token reuse detected for user {}; session family revoked", presented.getUserId());
            throw new UnauthorizedException(ErrorCode.REFRESH_INVALID);
        }
        if (!presented.isUsable(now)) {
            throw new UnauthorizedException(ErrorCode.REFRESH_INVALID);
        }
        presented.markRotated(now);
        User user = users.findById(presented.getUserId())
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.REFRESH_INVALID));
        return issueTokens(user, presented.getFamilyId(), RefreshTokenValues.successor(rawRefreshToken, successorKey));
    }

    /**
     * API6: another tab already rotated this token, so return the session's newest refresh token
     * with a fresh access token instead of treating the race as theft.
     */
    private TokenPair currentTokens(String rotatedValue, Instant now) {
        String value = rotatedValue;
        RefreshToken token;
        do {
            value = RefreshTokenValues.successor(value, successorKey);
            token = refreshTokens.findByTokenHash(RefreshTokenValues.hash(value))
                    .orElseThrow(() -> new UnauthorizedException(ErrorCode.REFRESH_INVALID));
        } while (token.wasRotated());
        if (!token.isUsable(now)) {
            throw new UnauthorizedException(ErrorCode.REFRESH_INVALID);
        }
        User user = users.findById(token.getUserId())
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.REFRESH_INVALID));
        return new TokenPair(jwtService.issue(user.getId()), value, token.getExpiresAt(), meService.toView(user));
    }

    /** Ends the session the cookie belongs to. Unknown or missing tokens are ignored (always 204). */
    @Transactional
    public void logOut(String rawRefreshToken) {
        if (rawRefreshToken == null) {
            return;
        }
        refreshTokens.findByTokenHash(RefreshTokenValues.hash(rawRefreshToken))
                .ifPresent(token -> refreshTokens.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    /** Changes the password and revokes every other session (ARCHITECTURE.md §9.2). */
    @Transactional
    public void changePassword(HouseholdContext context, String currentPassword, String newPassword,
                               String currentRawRefreshToken) {
        User user = users.findById(context.userId())
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.UNAUTHENTICATED));
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw ValidationException.ofField("currentPassword", "INVALID_VALUE", "Current password is incorrect.");
        }
        requireValidPassword("newPassword", newPassword);
        Instant now = clock.instant();
        user.changePassword(passwordEncoder.encode(newPassword), now);
        Optional<UUID> currentFamily = Optional.ofNullable(currentRawRefreshToken)
                .flatMap(raw -> refreshTokens.findByTokenHash(RefreshTokenValues.hash(raw)))
                .filter(token -> token.getUserId().equals(user.getId()))
                .map(RefreshToken::getFamilyId);
        if (currentFamily.isPresent()) {
            refreshTokens.revokeAllForUserExceptFamily(user.getId(), currentFamily.get(), now);
        } else {
            refreshTokens.revokeAllForUser(user.getId(), now);
        }
        events.publishEvent(new PasswordChanged(user.getId()));
        log.info("Password changed for user {}", user.getId());
    }

    private TokenPair startSession(User user) {
        return issueTokens(user, UUID.randomUUID(), RefreshTokenValues.newValue());
    }

    private TokenPair issueTokens(User user, UUID familyId, String rawRefreshToken) {
        Instant refreshExpiresAt = clock.instant().plus(refreshTokenTtl);
        refreshTokens.save(new RefreshToken(user.getId(), RefreshTokenValues.hash(rawRefreshToken), familyId,
                refreshExpiresAt));
        return new TokenPair(jwtService.issue(user.getId()), rawRefreshToken, refreshExpiresAt,
                meService.toView(user));
    }

    /**
     * Unknown emails are counted in memory so they lock just like real accounts and cannot be told
     * apart (API.md §12.2).
     */
    private void rejectUnknownEmail(String normalisedEmail) {
        RateLimiter.Decision decision = rateLimiter.tryAcquire("login-unknown:" + RefreshTokenValues.hash(normalisedEmail),
                LoginLockout.MAX_FAILURES, LoginLockout.FAILURE_WINDOW);
        if (!decision.allowed()) {
            throw new AccountLockedException(decision.resetSeconds());
        }
        throw new UnauthorizedException(ErrorCode.INVALID_CREDENTIALS);
    }

    static void requireValidPassword(String field, String password) {
        PasswordRules.violation(password).ifPresent(code -> {
            throw ValidationException.ofField(field, code,
                    "Use 8–72 characters with at least one letter and one number.");
        });
    }

    private static long ceilSeconds(Duration duration) {
        return Math.max(1, (duration.toMillis() + 999) / 1000);
    }
}

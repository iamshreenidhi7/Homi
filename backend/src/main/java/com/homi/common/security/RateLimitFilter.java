package com.homi.common.security;

import com.homi.common.error.ErrorCode;
import com.homi.common.error.ProblemResponses;
import com.homi.common.web.ClientIpResolver;
import com.homi.common.web.RateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Applies the request limits of API.md §12.1 (in memory, single instance). Runs after
 * authentication so per-user limits can use the {@link HouseholdContext}.
 */
class RateLimitFilter extends OncePerRequestFilter {

    private static final Duration MINUTE = Duration.ofMinutes(1);

    private final RateLimiter limiter;
    private final ClientIpResolver clientIps;
    private final ProblemResponses problems;

    RateLimitFilter(RateLimiter limiter, ClientIpResolver clientIps, ProblemResponses problems) {
        this.limiter = limiter;
        this.clientIps = clientIps;
        this.problems = problems;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !ApiPaths.path(request).startsWith(ApiPaths.V1 + "/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Limit limit = limitFor(request);
        RateLimiter.Decision decision = limiter.tryAcquire(limit.key(), limit.max(), limit.window());
        response.setHeader("RateLimit-Limit", String.valueOf(decision.limit()));
        response.setHeader("RateLimit-Remaining", String.valueOf(decision.remaining()));
        response.setHeader("RateLimit-Reset", String.valueOf(decision.resetSeconds()));
        if (!decision.allowed()) {
            problems.write(ErrorCode.RATE_LIMITED, decision.resetSeconds(), request, response);
            return;
        }
        chain.doFilter(request, response);
    }

    private Limit limitFor(HttpServletRequest request) {
        String path = ApiPaths.path(request).substring(ApiPaths.V1.length());
        boolean post = "POST".equals(request.getMethod());
        String ip = clientIps.resolve(request);
        if (post && (path.equals("/auth/signup") || path.equals("/auth/login")
                || path.startsWith("/auth/password-reset/"))) {
            return new Limit("auth:" + ip, 10, MINUTE);
        }
        if (post && path.equals("/auth/refresh")) {
            return new Limit("refresh:" + ip, 30, MINUTE);
        }
        if (post && (ApiPaths.path(request).equals(ApiPaths.ALEXA_WEBHOOK)
                || ApiPaths.path(request).equals(ApiPaths.ALEXA_TOKEN))) {
            // Many users share Amazon's addresses (API.md §12.1)
            return new Limit("alexa:" + ip, 300, MINUTE);
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof HomiAuthentication homi)) {
            return new Limit("anonymous:" + ip, 60, MINUTE);
        }
        String user = homi.getPrincipal().userId().toString();
        if (post && path.equals("/auth/password")) {
            return new Limit("password-change:" + user, 5, Duration.ofHours(1));
        }
        if (request.getMethod().equals("DELETE") && path.equals("/me")) {
            // The body has the password, so a stolen session must not be able to guess it
            return new Limit("account-deletion:" + user, 5, Duration.ofHours(1));
        }
        if (post && path.equals("/households/join")) {
            // Prevents invite-code guessing (API.md §12.1)
            return new Limit("join:" + user, 10, Duration.ofMinutes(15));
        }
        if (request.getMethod().equals("PUT") && path.endsWith("/photo")) {
            return new Limit("photo:" + user, 30, Duration.ofHours(1));
        }
        if (post && path.equals("/recipes/ideas")) {
            // Each call is billed by the AI provider (ADR 0032)
            return new Limit("recipe-ideas:" + user, 20, Duration.ofDays(1));
        }
        if (post && path.equals("/wardrobe/items/from-photo")) {
            // Each one may be a paid vision call; enough to add a whole wardrobe in one sitting
            return new Limit("photo-tagging:" + user, 60, Duration.ofHours(1));
        }
        return new Limit("user:" + user, 300, MINUTE);
    }

    private record Limit(String key, int max, Duration window) {
    }
}

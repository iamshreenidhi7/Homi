package com.homi.common.security;

import com.homi.common.error.ErrorCode;
import com.homi.common.error.ProblemResponses;
import com.homi.common.web.ClientIpResolver;
import com.homi.common.web.RateLimiter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;

/**
 * Filter chain for ARCHITECTURE.md §9 and §15: stateless bearer tokens, public auth endpoints,
 * everything else under {@code /api} authenticated, security headers, and Problem Details errors.
 * CSRF protection is not needed for header-authenticated calls; the cookie endpoints require the
 * {@code X-HOMI-Refresh} header instead (API.md §3.4). CORS stays disabled (same origin, AD1).
 */
@Configuration
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfig {

    /** bcrypt cost factor (ARCHITECTURE.md §9.3, NFR-SEC-02). */
    private static final int BCRYPT_STRENGTH = 12;

    private static final String CONTENT_SECURITY_POLICY = String.join("; ",
            "default-src 'self'",
            "img-src 'self' data: blob: https://res.cloudinary.com",
            "script-src 'self' https://www.gstatic.com",
            "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com",
            "font-src 'self' https://fonts.gstatic.com",
            "connect-src 'self' https://*.googleapis.com",
            "frame-ancestors 'none'",
            "object-src 'none'",
            "base-uri 'self'");

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, JwtService jwtService, UserAccountLookup users,
                                    MembershipLookup memberships, ProblemResponses problems,
                                    RateLimiter rateLimiter, ClientIpResolver clientIps) throws Exception {
        JwtAuthenticationFilter authenticationFilter =
                new JwtAuthenticationFilter(jwtService, users, memberships, problems);
        RateLimitFilter rateLimitFilter = new RateLimitFilter(rateLimiter, clientIps, problems);

        http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/signup", "/api/v1/auth/login", "/api/v1/auth/refresh",
                                "/api/v1/auth/logout", "/api/v1/auth/password-reset/**").permitAll()
                        // Called by Amazon: authenticated by its signature and by the client secret (ADR 0035)
                        .requestMatchers(HttpMethod.POST, ApiPaths.ALEXA_WEBHOOK, ApiPaths.ALEXA_TOKEN).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers("/api/v1/openapi.json", "/api/v1/openapi.json/**",
                                "/api/v1/swagger-ui.html", "/api/v1/swagger-ui/**").permitAll()
                        .requestMatchers("/api/**", "/actuator/**").authenticated()
                        // Everything else is the React build (single deployable, AD1)
                        .anyRequest().permitAll())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> {
                            Object failure = request.getAttribute(JwtAuthenticationFilter.FAILURE_ATTRIBUTE);
                            ErrorCode code = failure instanceof ErrorCode reason ? reason : ErrorCode.UNAUTHENTICATED;
                            problems.write(code, null, request, response);
                        })
                        .accessDeniedHandler((request, response, exception) ->
                                problems.write(ErrorCode.FORBIDDEN_ACTION, null, request, response)))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .frameOptions(frame -> frame.deny())
                        // The host ends TLS, so requests reach us as http and the default (https only)
                        // would never send HSTS. Browsers ignore the header on plain http (localhost).
                        .httpStrictTransportSecurity(hsts -> hsts.requestMatcher(AnyRequestMatcher.INSTANCE))
                        .referrerPolicy(referrer -> referrer.policy(
                                ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
                .addFilterBefore(authenticationFilter, AnonymousAuthenticationFilter.class)
                .addFilterAfter(rateLimitFilter, JwtAuthenticationFilter.class);
        return http.build();
    }
}

package com.homi.common.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;

/** Path groups used by the security filters (API.md §2.7 authorization levels). */
final class ApiPaths {

    static final String API_PREFIX = "/api/";
    static final String V1 = "/api/v1";
    static final String ALEXA_WEBHOOK = V1 + "/webhooks/alexa";
    static final String ALEXA_TOKEN = V1 + "/voice/alexa/token";

    /**
     * USER-level endpoints: authenticated, household not required (FR-HH-01 onboarding and account,
     * plus voice linking, the notification centre and push registration of API.md §8.12).
     */
    private static final Set<String> HOUSEHOLD_NOT_REQUIRED = Set.of(
            V1 + "/me", V1 + "/households", V1 + "/households/join");

    private ApiPaths() {
    }

    static boolean isApi(HttpServletRequest request) {
        return path(request).startsWith(API_PREFIX);
    }

    static boolean requiresHousehold(HttpServletRequest request) {
        String path = path(request);
        if (!path.startsWith(V1 + "/")) {
            return false;
        }
        return !(HOUSEHOLD_NOT_REQUIRED.contains(path)
                || path.startsWith(V1 + "/me/")
                || path.startsWith(V1 + "/auth/")
                || path.startsWith(V1 + "/voice/")
                || path.startsWith(V1 + "/notifications")
                || path.startsWith(V1 + "/push-subscriptions"));
    }

    static String path(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        return uri.substring(contextPath.length());
    }
}

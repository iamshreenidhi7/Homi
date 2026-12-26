package com.homi.voice.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.homi.voice.application.AlexaLinkService;
import com.homi.voice.application.AlexaLinkService.IssuedTokens;
import io.swagger.v3.oas.annotations.Hidden;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The OAuth 2.0 token endpoint Alexa calls (API.md §8.13, ADR 0035). PUBLIC; authenticated by the
 * client secret, sent as HTTP Basic or in the form. Requests and errors follow RFC 6749 §5, not
 * Problem Details, because Amazon is the only caller.
 */
@Hidden
@RestController
class AlexaTokenController {

    private static final String BASIC = "Basic ";

    private final AlexaLinkService links;

    AlexaTokenController(AlexaLinkService links) {
        this.links = links;
    }

    @PostMapping(path = "/api/v1/voice/alexa/token", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ResponseEntity<Object> token(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(name = "client_id", required = false) String clientId,
            @RequestParam(name = "client_secret", required = false) String clientSecret,
            @RequestParam(name = "grant_type", defaultValue = "") String grantType,
            @RequestParam(defaultValue = "") String code,
            @RequestParam(name = "redirect_uri", defaultValue = "") String redirectUri,
            @RequestParam(name = "refresh_token", defaultValue = "") String refreshToken) {
        String[] client = basicCredentials(authorization).orElse(new String[] {clientId, clientSecret});
        if (!links.isClient(client[0], client[1])) {
            return error(HttpStatus.UNAUTHORIZED, "invalid_client");
        }
        Optional<IssuedTokens> issued;
        switch (grantType) {
            case "authorization_code" -> issued = links.exchangeCode(code, redirectUri);
            case "refresh_token" -> issued = links.refresh(refreshToken);
            default -> {
                return error(HttpStatus.BAD_REQUEST, "unsupported_grant_type");
            }
        }
        return issued.map(tokens -> answer(HttpStatus.OK, new Tokens(tokens.accessToken(), "Bearer",
                        tokens.expiresIn().toSeconds(), tokens.refreshToken())))
                .orElseGet(() -> error(HttpStatus.BAD_REQUEST, "invalid_grant"));
    }

    /** Client ID and secret; empty when the header is absent or malformed. */
    private static Optional<String[]> basicCredentials(String header) {
        if (header == null || !header.regionMatches(true, 0, BASIC, 0, BASIC.length())) {
            return Optional.empty();
        }
        try {
            String decoded = new String(Base64.getDecoder().decode(header.substring(BASIC.length()).strip()),
                    StandardCharsets.UTF_8);
            String[] parts = decoded.split(":", 2);
            return parts.length < 2 ? Optional.empty() : Optional.of(new String[] {
                    URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                    URLDecoder.decode(parts[1], StandardCharsets.UTF_8)});
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
    }

    private static ResponseEntity<Object> error(HttpStatus status, String code) {
        return answer(status, new OAuthError(code));
    }

    private static ResponseEntity<Object> answer(HttpStatus status, Object body) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(body);
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Tokens(@JsonProperty("access_token") String accessToken, @JsonProperty("token_type") String tokenType,
                  @JsonProperty("expires_in") long expiresIn, @JsonProperty("refresh_token") String refreshToken) {
    }

    record OAuthError(String error) {
    }
}

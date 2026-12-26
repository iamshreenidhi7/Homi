package com.homi.voice.api;

import com.homi.common.security.HouseholdContext;
import com.homi.voice.application.AlexaLinkService;
import com.homi.voice.application.AlexaLinkService.AlexaStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** API.md §8.13 Voice: the signed-in user's own Alexa link. USER level. */
@RestController
@RequestMapping("/api/v1/voice/alexa")
class AlexaLinkController {

    private final AlexaLinkService links;

    AlexaLinkController(AlexaLinkService links) {
        this.links = links;
    }

    @GetMapping
    AlexaStatus status(HouseholdContext context) {
        return links.status(context.userId());
    }

    /** The user pressed "Link Alexa" on the consent page. */
    @PostMapping("/authorization")
    AlexaAuthorization authorize(HouseholdContext context, @Valid @RequestBody AuthorizeAlexaRequest request) {
        return new AlexaAuthorization(links.authorize(context.userId(), request.clientId(), request.redirectUri(),
                request.state()));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unlink(HouseholdContext context) {
        links.unlink(context.userId());
    }

    /** The query parameters Alexa opened the consent page with. */
    record AuthorizeAlexaRequest(
            @NotBlank @Size(max = 200) String clientId,
            @NotBlank @Size(max = 500) String redirectUri,
            @NotBlank @Size(max = 4000) String state) {
    }

    record AlexaAuthorization(String redirectUrl) {
    }
}

package com.homi.voice.api;

import com.homi.voice.application.AlexaResponse;
import com.homi.voice.application.AlexaSkillService;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** API.md §11.3: requests from the Alexa service. PUBLIC; authenticated by Amazon's signature. */
@Hidden
@RestController
class AlexaWebhookController {

    private final AlexaSkillService skill;

    AlexaWebhookController(AlexaSkillService skill) {
        this.skill = skill;
    }

    @PostMapping("/api/v1/webhooks/alexa")
    AlexaResponse handle(@RequestBody byte[] body,
                         @RequestHeader(name = "SignatureCertChainUrl", required = false) String certificateChainUrl,
                         @RequestHeader(name = "Signature-256", required = false) String signature) {
        return skill.handle(body, certificateChainUrl, signature);
    }
}

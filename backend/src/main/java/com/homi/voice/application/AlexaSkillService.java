package com.homi.voice.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homi.common.error.ErrorCode;
import com.homi.common.error.HomiException;
import com.homi.common.security.MembershipLookup;
import com.homi.voice.domain.VoiceSecrets;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Answers Alexa skill requests (API.md §11.3, ADR 0035): checks that the request is genuine,
 * finds the HOMI user from the linked account's token, and runs one voice command.
 */
@Service
public class AlexaSkillService {

    /** The most Amazon allows. Within it, a replayed command is stopped by its source key. */
    static final Duration MAX_REQUEST_AGE = Duration.ofSeconds(150);
    private static final String EXAMPLES =
            "You can say, set a reminder, add milk to the shopping list, or, what do I need to do today.";
    private static final Logger log = LoggerFactory.getLogger(AlexaSkillService.class);

    private final AlexaProperties properties;
    private final AlexaSignatureVerifier signatures;
    private final AlexaLinkService links;
    private final MembershipLookup memberships;
    private final VoiceCommands commands;
    private final ObjectMapper json;
    private final Clock clock;

    AlexaSkillService(AlexaProperties properties, AlexaSignatureVerifier signatures, AlexaLinkService links,
                      MembershipLookup memberships, VoiceCommands commands, ObjectMapper json, Clock clock) {
        this.properties = properties;
        this.signatures = signatures;
        this.links = links;
        this.memberships = memberships;
        this.commands = commands;
        this.json = json;
        this.clock = clock;
    }

    /** @param body the exact bytes received; the signature covers them */
    public AlexaResponse handle(byte[] body, String certificateChainUrl, String signature) {
        links.requireEnabled();
        signatures.verify(body, certificateChainUrl, signature);
        JsonNode root = parse(body);
        requireOurSkill(root);
        requireRecent(root.at("/request/timestamp").asText());
        try {
            return answer(root);
        } catch (RuntimeException failure) {
            // Alexa would read out a generic error; ours is clearer, and the cause is in the log
            log.error("Alexa request failed ({})", root.at("/request/intent/name").asText("-"), failure);
            return AlexaResponse.say("Sorry, something went wrong in HOMI. Please try again.");
        }
    }

    private AlexaResponse answer(JsonNode root) {
        JsonNode request = root.path("request");
        String type = request.path("type").asText();
        if (!type.equals("LaunchRequest") && !type.equals("IntentRequest")) {
            return AlexaResponse.empty();
        }
        String intent = request.at("/intent/name").asText();
        switch (intent) {
            case "AMAZON.StopIntent", "AMAZON.CancelIntent", "AMAZON.NavigateHomeIntent" -> {
                return AlexaResponse.say("Okay.");
            }
            case "AMAZON.HelpIntent" -> {
                return AlexaResponse.ask("HOMI can add reminders and shopping, and read today's tasks. " + EXAMPLES,
                        EXAMPLES);
            }
            default -> {
                // needs a linked account
            }
        }
        Optional<UUID> userId = Optional.of(root.at("/context/System/user/accessToken").asText())
                .filter(token -> !token.isEmpty())
                .flatMap(links::findUser);
        if (userId.isEmpty()) {
            return AlexaResponse.linkAccount("Please link your HOMI account first. I've sent a link to your Alexa app.");
        }
        Optional<UUID> householdId = memberships.findMembership(userId.get())
                .map(MembershipLookup.Membership::householdId);
        if (householdId.isEmpty()) {
            return AlexaResponse.say("You're not in a household yet. Open HOMI to create or join one, then try again.");
        }
        VoiceCommands.Speaker speaker = new VoiceCommands.Speaker(householdId.get(), userId.get(),
                "ALEXA:" + request.path("requestId").asText());
        if (type.equals("LaunchRequest")) {
            return AlexaResponse.ask("Welcome to HOMI. " + EXAMPLES, EXAMPLES);
        }
        return switch (intent) {
            case "AddReminderIntent" -> commands.addReminder(speaker, slot(request, "task"), slot(request, "date"),
                    slot(request, "time"));
            case "AddShoppingItemIntent" -> commands.addShoppingItem(speaker, slot(request, "item"));
            case "TodaysTasksIntent" -> commands.todaysTasks(speaker);
            default -> AlexaResponse.ask("Sorry, I didn't get that. " + EXAMPLES, EXAMPLES);
        };
    }

    private JsonNode parse(byte[] body) {
        try {
            return json.readTree(body);
        } catch (IOException notJson) {
            throw invalid();
        }
    }

    private void requireOurSkill(JsonNode root) {
        if (!VoiceSecrets.matches(properties.skillId(), root.at("/context/System/application/applicationId").asText())) {
            throw invalid();
        }
    }

    private void requireRecent(String timestamp) {
        try {
            if (Duration.between(Instant.parse(timestamp), clock.instant()).abs().compareTo(MAX_REQUEST_AGE) > 0) {
                throw invalid();
            }
        } catch (DateTimeParseException missing) {
            throw invalid();
        }
    }

    private static String slot(JsonNode request, String name) {
        return request.path("intent").path("slots").path(name).path("value").asText("").strip();
    }

    private static HomiException invalid() {
        return new HomiException(ErrorCode.VALIDATION_FAILED, "This request isn't valid.");
    }
}

package com.homi.voice.application;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** The JSON answer the Alexa Skills Kit expects (not a HOMI API schema). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AlexaResponse(String version, Body response) {

    private static final String VERSION = "1.0";

    /** Says {@code text} and ends the conversation. */
    static AlexaResponse say(String text) {
        return new AlexaResponse(VERSION, new Body(Speech.of(text), null, null, null, true));
    }

    /** Says {@code text} and listens for any command. */
    static AlexaResponse ask(String text, String reprompt) {
        return new AlexaResponse(VERSION, new Body(Speech.of(text), null, Reprompt.of(reprompt), null, false));
    }

    /** Asks for one missing detail of the current command. */
    static AlexaResponse askFor(String slot, String question) {
        return new AlexaResponse(VERSION, new Body(Speech.of(question), null, Reprompt.of(question),
                List.of(new Directive("Dialog.ElicitSlot", slot)), false));
    }

    /** Says {@code text} and shows the card with the link button in the Alexa app. */
    static AlexaResponse linkAccount(String text) {
        return new AlexaResponse(VERSION, new Body(Speech.of(text), new Card("LinkAccount"), null, null, true));
    }

    /** For notices such as {@code SessionEndedRequest}, where speech is not allowed. */
    static AlexaResponse empty() {
        return new AlexaResponse(VERSION, new Body(null, null, null, null, null));
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Body(Speech outputSpeech, Card card, Reprompt reprompt, List<Directive> directives,
                       @JsonProperty("shouldEndSession") Boolean shouldEndSession) {
    }

    public record Speech(String type, String text) {

        static Speech of(String text) {
            return new Speech("PlainText", text);
        }
    }

    public record Reprompt(Speech outputSpeech) {

        static Reprompt of(String text) {
            return new Reprompt(Speech.of(text));
        }
    }

    public record Card(String type) {
    }

    public record Directive(String type, String slotToElicit) {
    }
}

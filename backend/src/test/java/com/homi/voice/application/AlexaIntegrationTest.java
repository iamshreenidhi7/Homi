package com.homi.voice.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.homi.notifications.application.ReminderDispatcherJob;
import com.homi.support.IntegrationTest;
import com.homi.support.TestApi;
import com.homi.support.TestApi.Household;
import com.homi.support.TestApi.Session;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Alexa account linking and voice commands (ADR 0035, API.md §8.13 and §11.3), with requests signed
 * like Amazon's. The clock starts on Thursday 10 December 2026 at 13:30 in Asia/Kolkata.
 */
@TestPropertySource(properties = {
        "homi.alexa.skill-id=" + AlexaIntegrationTest.SKILL_ID,
        "homi.alexa.client-id=test-client",
        "homi.alexa.client-secret=test-only-secret",
        "homi.alexa.redirect-uris=https://layla.amazon.com/api/skill/link/TEST, " + AlexaIntegrationTest.REDIRECT_URI})
class AlexaIntegrationTest extends IntegrationTest {

    static final String SKILL_ID = "amzn1.ask.skill.test";
    static final String REDIRECT_URI = "https://pitangui.amazon.com/api/skill/link/TEST";
    private static final AlexaTestSigner SIGNER = new AlexaTestSigner();

    @TestConfiguration
    static class TestAmazon {

        @Bean
        @Primary
        AlexaCertificateSource testCertificates() {
            return url -> SIGNER.chain("amazon");
        }

        @Bean
        @Primary
        AlexaConfig.AlexaTrust testTrust() throws Exception {
            return SIGNER.trust("root");
        }
    }

    @Autowired
    private ReminderDispatcherJob reminders;

    private Household household;
    private Session asha;
    private String token;

    @BeforeEach
    void linkAsha() throws Exception {
        household = api.ownerWithHousehold("Asha", "Rao family");
        asha = household.owner();
        token = link(asha).get("access_token").asText();
    }

    // ---- Account linking ----

    @Test
    void linksShowsStatusAndUnlinks() throws Exception {
        mvc.perform(get("/api/v1/voice/alexa").with(asha.auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.linked").value(true))
                .andExpect(jsonPath("$.linkedAt").value("2026-12-10T08:00:00Z"));

        mvc.perform(delete("/api/v1/voice/alexa").with(asha.auth())).andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/voice/alexa").with(asha.auth())).andExpect(jsonPath("$.linked").value(false));
        say(token, "TodaysTasksIntent", Map.of())
                .andExpect(jsonPath("$.response.card.type").value("LinkAccount"));
    }

    @Test
    void linkingNeedsASignedInUserAndAmazonsExactAddress() throws Exception {
        Map<String, String> request = Map.of("clientId", "test-client", "redirectUri", REDIRECT_URI, "state", "s");
        mvc.perform(post("/api/v1/voice/alexa/authorization").contentType(MediaType.APPLICATION_JSON)
                .content(api.json(request))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/voice/alexa")).andExpect(status().isUnauthorized());

        for (Map.Entry<String, String> wrong : Map.of("clientId", "other",
                "redirectUri", REDIRECT_URI + "/evil", "state", "").entrySet()) {
            Map<String, String> changed = new HashMap<>(request);
            changed.put(wrong.getKey(), wrong.getValue());
            mvc.perform(api.asJson(post("/api/v1/voice/alexa/authorization"), asha, changed))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void aCodeWorksOnceForItsAddressAndOnlyForFiveMinutes() throws Exception {
        String code = authorize(asha, "a b&c=d");
        exchange(code, REDIRECT_URI).andExpect(status().isOk());
        exchange(code, REDIRECT_URI).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_grant"));

        exchange(authorize(asha, "s"), "https://layla.amazon.com/api/skill/link/TEST")
                .andExpect(status().isBadRequest());

        String expired = authorize(asha, "s");
        clock.advance(Duration.ofMinutes(5));
        exchange(expired, REDIRECT_URI).andExpect(status().isBadRequest());
    }

    @Test
    void tokensNeedTheClientSecretInTheFormOrAsBasic() throws Exception {
        String code = authorize(asha, "s");
        mvc.perform(tokenRequest().param("grant_type", "authorization_code").param("code", code)
                        .param("redirect_uri", REDIRECT_URI).param("client_id", "test-client")
                        .param("client_secret", "wrong"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("invalid_client"));
        mvc.perform(tokenRequest().param("grant_type", "password").param("client_id", "test-client")
                        .param("client_secret", "test-only-secret"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("unsupported_grant_type"));
        mvc.perform(tokenRequest().param("grant_type", "authorization_code").param("code", code)
                        .param("redirect_uri", REDIRECT_URI).param("client_id", "test-client")
                        .param("client_secret", "test-only-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token_type").value("Bearer"))
                .andExpect(jsonPath("$.expires_in").value(3600));
    }

    @Test
    void anExpiredAccessTokenIsRenewedWithTheRefreshToken() throws Exception {
        JsonNode tokens = link(asha);
        clock.advance(Duration.ofHours(1));
        say(tokens.get("access_token").asText(), "TodaysTasksIntent", Map.of())
                .andExpect(jsonPath("$.response.card.type").value("LinkAccount"));

        JsonNode renewed = api.read(mvc.perform(asClient(tokenRequest()).param("grant_type", "refresh_token")
                        .param("refresh_token", tokens.get("refresh_token").asText()))
                .andExpect(status().isOk())
                .andReturn().getResponse());

        say(renewed.get("access_token").asText(), "TodaysTasksIntent", Map.of())
                .andExpect(speech("You have nothing to do today."));
    }

    @Test
    void anAlexaTokenDoesNotOpenTheRestOfTheApi() throws Exception {
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changingThePasswordUnlinksAlexa() throws Exception {
        mvc.perform(api.asJson(post("/api/v1/auth/password"), asha,
                        Map.of("currentPassword", TestApi.PASSWORD, "newPassword", "NewPassword456")))
                .andExpect(status().isNoContent());

        say(token, "TodaysTasksIntent", Map.of())
                .andExpect(jsonPath("$.response.card.type").value("LinkAccount"));
    }

    // ---- Genuine requests only ----

    @Test
    void rejectsUnsignedOldAndForeignRequests() throws Exception {
        byte[] body = request(token, "TodaysTasksIntent", Map.of(), "r1", SKILL_ID, clock.instant());
        mvc.perform(post("/api/v1/webhooks/alexa").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        send(request(token, "TodaysTasksIntent", Map.of(), "r2", SKILL_ID, clock.instant().minusSeconds(151)))
                .andExpect(status().isBadRequest());
        send(request(token, "TodaysTasksIntent", Map.of(), "r3", "amzn1.ask.skill.other", clock.instant()))
                .andExpect(status().isBadRequest());
        send("[]".getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest());
    }

    // ---- Commands ----

    @Test
    void addsAReminderThatArrivesAtTheTimeAskedFor() throws Exception {
        say(token, "AddReminderIntent", Map.of("task", "pay rent", "date", "2026-12-11", "time", "18:00"))
                .andExpect(speech("Okay. HOMI will remind you tomorrow at 6 PM: pay rent."))
                .andExpect(jsonPath("$.response.shouldEndSession").value(true));

        asha = at("2026-12-11T12:29:00Z");
        reminders.run();
        mvc.perform(get("/api/v1/notifications").with(asha.auth())).andExpect(jsonPath("$.items", hasSize(0)));
        asha = at("2026-12-11T12:30:00Z");
        reminders.run();
        mvc.perform(get("/api/v1/notifications").with(asha.auth()))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].title").value("Reminder: Pay rent"));
    }

    @Test
    void asksForWhateverTheReminderIsMissing() throws Exception {
        say(token, "AddReminderIntent", Map.of()).andExpect(asksFor("task"));
        say(token, "AddReminderIntent", Map.of("task", "pay rent")).andExpect(asksFor("time"));
        say(token, "AddReminderIntent", Map.of("task", "pay rent", "time", "EV")).andExpect(asksFor("time"));
        say(token, "AddReminderIntent", Map.of("task", "pay rent", "date", "2026-W51", "time", "18:00"))
                .andExpect(asksFor("date"));
        say(token, "AddReminderIntent", Map.of("task", "pay rent", "date", "2026-12-10", "time", "13:00"))
                .andExpect(asksFor("time"))
                .andExpect(speech("That time has already passed. What time should I remind you?"));

        say(token, "TodaysTasksIntent", Map.of()).andExpect(speech("You have nothing to do today."));
    }

    @Test
    void withoutADayUsesTheNextTimeTheClockShowsIt() throws Exception {
        say(token, "AddReminderIntent", Map.of("task", "call mum", "time", "14:00"))
                .andExpect(speech("Okay. HOMI will remind you today at 2 PM: call mum."));
        say(token, "AddReminderIntent", Map.of("task", "call dad", "time", "09:30"))
                .andExpect(speech("Okay. HOMI will remind you tomorrow at 9:30 AM: call dad."));
    }

    @Test
    void aRepeatedRequestChangesNothing() throws Exception {
        byte[] reminder = request(token, "AddReminderIntent", Map.of("task", "pay rent", "time", "18:00"), "same-1",
                SKILL_ID, clock.instant());
        send(reminder).andExpect(status().isOk());
        send(reminder).andExpect(status().isOk());
        byte[] item = request(token, "AddShoppingItemIntent", Map.of("item", "candles"), "same-2", SKILL_ID,
                clock.instant());
        send(item).andExpect(speech("I added candles to your shopping list."));
        send(item).andExpect(speech("I added candles to your shopping list."));

        say(token, "TodaysTasksIntent", Map.of()).andExpect(speech("You have 1 task to do today: Pay rent at 6 PM."));
        mvc.perform(get("/api/v1/shopping-items").with(asha.auth())).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void addsPantryItemsAndCustomItemsToTheSharedList() throws Exception {
        say(token, "AddShoppingItemIntent", Map.of("item", "tomatoes"))
                .andExpect(speech("I added tomatoes to your shopping list."));
        say(token, "AddShoppingItemIntent", Map.of("item", "tomato"))
                .andExpect(speech("Your shopping list already has tomato."));
        say(token, "AddShoppingItemIntent", Map.of("item", "birthday candles")).andExpect(status().isOk());
        say(token, "AddShoppingItemIntent", Map.of()).andExpect(asksFor("item"));

        Session ravi = api.memberOf(household, "Ravi");
        String list = mvc.perform(get("/api/v1/shopping-items").with(ravi.auth()))
                .andExpect(jsonPath("$", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        assertThat(list).contains("Tomato").contains("Birthday candles");
    }

    @Test
    void readsOnlyTheSpeakersTasksWithOverdueOnesFirst() throws Exception {
        Session ravi = api.memberOf(household, "Ravi");
        createTask(ravi, Map.of("title", "Ravi's secret", "dueDate", "2026-12-10"));
        createTask(asha, Map.of("title", "Water plants", "dueDate", "2026-12-10", "dueTime", "09:00"));
        createTask(asha, Map.of("title", "Pay rent", "dueDate", "2026-12-10", "dueTime", "18:30"));
        createTask(asha, Map.of("title", "Call mum", "dueDate", "2026-12-10"));

        say(token, "TodaysTasksIntent", Map.of()).andExpect(speech("You have 1 overdue task: Water plants at 9 AM. "
                + "You have 2 tasks to do today: Pay rent at 6:30 PM and Call mum."));
    }

    @Test
    void helpsWithoutALinkAndStaysSilentWhenTheSessionEnds() throws Exception {
        say(null, "AMAZON.HelpIntent", Map.of()).andExpect(jsonPath("$.response.shouldEndSession").value(false));
        say(null, "AMAZON.StopIntent", Map.of()).andExpect(jsonPath("$.response.shouldEndSession").value(true));
        say(null, "TodaysTasksIntent", Map.of()).andExpect(jsonPath("$.response.card.type").value("LinkAccount"));
        say(token, "AMAZON.FallbackIntent", Map.of())
                .andExpect(jsonPath("$.response.outputSpeech.text").value(containsString("didn't get that")));
        send(api.json(envelope(null, Map.of("type", "SessionEndedRequest", "requestId", "end",
                "timestamp", clock.instant().toString()), SKILL_ID)).getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response.outputSpeech").doesNotExist());
    }

    @Test
    void aUserWithoutAHouseholdIsToldToJoinOne() throws Exception {
        say(link(api.signUp("Meera")).get("access_token").asText(), "TodaysTasksIntent", Map.of())
                .andExpect(jsonPath("$.response.outputSpeech.text").value(containsString("not in a household")));
    }

    // ---- Helpers ----

    /** Moves the clock and signs Asha in again there. */
    private Session at(String instant) throws Exception {
        clock.set(Instant.parse(instant));
        return api.refreshed(asha);
    }

    private void createTask(Session user, Map<String, Object> task) throws Exception {
        mvc.perform(api.asJson(post("/api/v1/tasks"), user, task)).andExpect(status().isCreated());
    }

    private JsonNode link(Session user) throws Exception {
        MockHttpServletResponse response = exchange(authorize(user, "s"), REDIRECT_URI)
                .andExpect(status().isOk()).andReturn().getResponse();
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).contains("no-store");
        return api.read(response);
    }

    /** Presses "Link Alexa" and returns the code from the address the browser is sent to. */
    private String authorize(Session user, String state) throws Exception {
        String url = api.read(mvc.perform(api.asJson(post("/api/v1/voice/alexa/authorization"), user,
                        Map.of("clientId", "test-client", "redirectUri", REDIRECT_URI, "state", state)))
                .andExpect(status().isOk()).andReturn().getResponse()).get("redirectUrl").asText();
        assertThat(url).startsWith(REDIRECT_URI + "?");
        var query = UriComponentsBuilder.fromUriString(url).build().getQueryParams();
        assertThat(URLDecoder.decode(query.getFirst("state"), StandardCharsets.UTF_8)).isEqualTo(state);
        return query.getFirst("code");
    }

    private ResultActions exchange(String code, String redirectUri) throws Exception {
        return mvc.perform(asClient(tokenRequest()).param("grant_type", "authorization_code").param("code", code)
                .param("redirect_uri", redirectUri));
    }

    private static MockHttpServletRequestBuilder tokenRequest() {
        return post("/api/v1/voice/alexa/token").contentType(MediaType.APPLICATION_FORM_URLENCODED);
    }

    private static MockHttpServletRequestBuilder asClient(MockHttpServletRequestBuilder request) {
        return request.headers(basic());
    }

    private static HttpHeaders basic() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBasicAuth("test-client", "test-only-secret");
        return headers;
    }

    private ResultActions say(String accessToken, String intent, Map<String, String> slots) throws Exception {
        return send(request(accessToken, intent, slots, UUID.randomUUID().toString(), SKILL_ID, clock.instant()));
    }

    private ResultActions send(byte[] body) throws Exception {
        return mvc.perform(post("/api/v1/webhooks/alexa").contentType(MediaType.APPLICATION_JSON).content(body)
                .header("SignatureCertChainUrl", AlexaTestSigner.CHAIN_URL)
                .header("Signature-256", SIGNER.sign("amazon", body)));
    }

    private byte[] request(String accessToken, String intent, Map<String, String> slots, String requestId,
                           String skillId, Instant timestamp) throws Exception {
        Map<String, Object> slotValues = new HashMap<>();
        slots.forEach((name, value) -> slotValues.put(name, Map.of("name", name, "value", value)));
        return api.json(envelope(accessToken, Map.of("type", "IntentRequest", "requestId", requestId, "timestamp",
                timestamp.toString(), "locale", "en-IN", "intent", Map.of("name", intent, "slots", slotValues)), skillId))
                .getBytes(StandardCharsets.UTF_8);
    }

    private static Map<String, Object> envelope(String accessToken, Map<String, Object> request, String skillId) {
        Map<String, String> user = accessToken == null ? Map.of("userId", "amzn1.ask.account.test")
                : Map.of("userId", "amzn1.ask.account.test", "accessToken", accessToken);
        return Map.of("version", "1.0", "context", Map.of("System",
                Map.of("application", Map.of("applicationId", skillId), "user", user)), "request", request);
    }

    private static ResultMatcher speech(String text) {
        return jsonPath("$.response.outputSpeech.text").value(text);
    }

    private static ResultMatcher asksFor(String slot) {
        return result -> {
            jsonPath("$.response.directives[0].type").value("Dialog.ElicitSlot").match(result);
            jsonPath("$.response.directives[0].slotToElicit").value(slot).match(result);
            jsonPath("$.response.shouldEndSession").value(false).match(result);
        };
    }
}

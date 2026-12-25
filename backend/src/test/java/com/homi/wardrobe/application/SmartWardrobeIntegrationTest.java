package com.homi.wardrobe.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.homi.support.IntegrationTest;
import com.homi.support.TestApi.Household;
import com.homi.support.TestApi.Session;
import com.homi.wardrobe.domain.DayWeather;
import com.homi.wardrobe.domain.DayWeather.Condition;
import com.homi.wardrobe.domain.DayWeather.Source;
import com.homi.wardrobe.domain.Place;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

/** ADR 0032 end to end, with a fake weather service. Today is Thursday 10 December 2026. */
@Import(SmartWardrobeIntegrationTest.FakeWeatherConfig.class)
class SmartWardrobeIntegrationTest extends IntegrationTest {

    private static final Map<String, Object> PUNE = Map.of("name", "Pune", "region", "Maharashtra, India",
            "latitude", 18.52, "longitude", 73.85);

    @Autowired
    private FakeWeather weather;

    @Autowired
    private JdbcTemplate jdbc;

    private Household household;
    private Session owner;
    private Session member;

    @BeforeEach
    void createHousehold() throws Exception {
        household = api.ownerWithHousehold("Asha", "Rao family");
        owner = household.owner();
        member = api.memberOf(household, "Ravi");
        weather.isUp = true;
        weather.isWet = false;
    }

    @Test
    void aPhotoAndACategoryAreEnough() throws Exception {
        JsonNode item = upload("TOP", photo(new Color(0x1D2B50)));

        assertThat(item.get("colour").asText()).isEqualTo("NAVY");
        assertThat(item.get("pattern").asText()).isEqualTo("SOLID");
        assertThat(item.get("tagSource").asText()).isEqualTo("PHOTO");
        assertThat(item.get("needsReview").asBoolean()).isTrue();
        assertThat(item.get("occasions")).isNotEmpty();
        assertThat(item.get("photoUrl").asText()).startsWith("/dev-images/");

        mvc.perform(api.asJson(patch("/api/v1/wardrobe/items/" + item.get("id").asText()), owner,
                        Map.of("warmth", "LIGHT", "rainReady", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.warmth").value("LIGHT"))
                .andExpect(jsonPath("$.rainReady").value(true))
                .andExpect(jsonPath("$.needsReview").value(false));
    }

    @Test
    void theTypeIsKeptFilteredAndChecked() throws Exception {
        JsonNode kurta = upload("TOP", "KURTA", photo(new Color(0x701F2B)));
        upload("TOP", "CROP_TOP", photo(new Color(0x101012)));
        upload("OUTERWEAR", "BLAZER", photo(new Color(0x1D2B50)));
        JsonNode set = upload("KURTA_SET", photo(new Color(0x701F2B)));
        assertThat(kurta.get("clothingType").asText()).isEqualTo("KURTA");
        assertThat(kurta.get("occasions").toString()).contains("ETHNIC_FESTIVE");
        assertThat(set.get("clothingType").isNull()).isTrue();

        mvc.perform(get("/api/v1/wardrobe/items").param("clothingType", "KURTA").with(owner.auth()))
                .andExpect(jsonPath("$.items", hasSize(1)));
        mvc.perform(get("/api/v1/wardrobe/items").param("category", "TOP", "OUTERWEAR")
                        .param("clothingType", "KURTA").with(owner.auth()))
                .andExpect(jsonPath("$.items", hasSize(2)));

        String path = "/api/v1/wardrobe/items/" + kurta.get("id").asText();
        mvc.perform(api.asJson(patch(path), owner, Map.of("clothingType", "BLAZER")))
                .andExpect(status().isBadRequest());
        mvc.perform(api.asJson(patch(path), owner, Map.of("clothingType", "LONG_KURTI")))
                .andExpect(jsonPath("$.clothingType").value("LONG_KURTI"));
        mvc.perform(api.asJson(patch(path), owner, Map.of("category", "DRESS")))
                .andExpect(jsonPath("$.category").value("DRESS"))
                .andExpect(jsonPath("$.clothingType").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void anOptionWithABorrowedPieceAndAddedExtrasCanBeWorn() throws Exception {
        upload("TOP", "FITTED_TOP", photo(new Color(0x101012)));
        upload("DRESS", photo(new Color(0x101012)));
        upload("BOTTOM", photo(new Color(0x101012)));
        JsonNode shoes = upload("FOOTWEAR", photo(new Color(0x101012)));
        upload("ACCESSORY", "EARRINGS", photo(new Color(0xF2CC40)));
        upload("ACCESSORY", "GLOVES", photo(new Color(0x101012)));
        mvc.perform(api.asJson(patch("/api/v1/wardrobe/items/" + shoes.get("id").asText()), owner,
                Map.of("occasions", List.of("PARTY")))).andExpect(status().isOk());

        JsonNode answer = api.read(mvc.perform(api.asJson(post("/api/v1/outfits/options"), owner,
                        Map.of("text", "brunch with friends")))
                .andExpect(jsonPath("$.understood.occasionGuessed").value(false))
                .andReturn().getResponse());
        assertThat(answer.get("options")).isEmpty();
        JsonNode party = api.read(mvc.perform(api.asJson(post("/api/v1/outfits/options"), owner,
                        Map.of("text", "birthday today")))
                .andExpect(jsonPath("$.understood.occasion").value("PARTY"))
                .andReturn().getResponse()).get("options").get(0);
        assertThat(party.get("aspects").get(0).get("aspect").asText()).isEqualTo("OCCASION");
        assertThat(party.get("extras").findValuesAsText("clothingType"))
                .contains("BLAZER", "BAG", "NECKLACE", "EARRINGS");

        java.util.Set<String> ids = new java.util.LinkedHashSet<>();
        party.get("items").forEach(item -> ids.add(item.get("id").asText()));
        party.get("extras").forEach(extra -> extra.get("items").forEach(item -> ids.add(item.get("id").asText())));
        mvc.perform(api.asJson(post("/api/v1/outfits/wear"), owner,
                Map.of("clothingItemIds", ids, "occasion", "PARTY"))).andExpect(status().isOk());

        mvc.perform(api.asJson(post("/api/v1/outfits/options"), owner, Map.of("text", "something nice")))
                .andExpect(jsonPath("$.understood.occasionGuessed").value(true));
    }

    @Test
    void anUnreadableOrWrongFileIsHandled() throws Exception {
        byte[] brokenPng = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};
        assertThat(upload("BOTTOM", brokenPng).get("needsReview").asBoolean()).isTrue();

        mvc.perform(multipart("/api/v1/wardrobe/items/from-photo")
                        .file(new MockMultipartFile("file", "a.png", "image/png", "GIF89a....".getBytes()))
                        .param("category", "TOP").with(owner.auth()))
                .andExpect(status().isUnsupportedMediaType());
        mvc.perform(multipart("/api/v1/wardrobe/items/from-photo")
                        .file(new MockMultipartFile("file", "a.png", "image/png", brokenPng)).param("category", "TOP"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void optionsFollowTheRequestAndTheWeather_US_64() throws Exception {
        upload("TOP", photo(new Color(0xF6F6F5), new Color(0x444444)));
        upload("TOP", photo(new Color(0xC4302B)));
        upload("BOTTOM", photo(new Color(0x1D2B50)));
        upload("FOOTWEAR", photo(new Color(0x101012)));
        mvc.perform(api.asJson(put("/api/v1/wardrobe/weather-city"), owner, PUNE)).andExpect(status().isOk());
        weather.isWet = true;

        mvc.perform(api.asJson(post("/api/v1/outfits/options"), owner, Map.of("text", "movie tomorrow in red")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.understood.occasion").value("CASUAL"))
                .andExpect(jsonPath("$.understood.date").value("2026-12-11"))
                .andExpect(jsonPath("$.understood.colour").value("RED"))
                .andExpect(jsonPath("$.city.name").value("Pune"))
                .andExpect(jsonPath("$.weather.rainChance").value(80))
                .andExpect(jsonPath("$.options", hasSize(2)))
                .andExpect(jsonPath("$.options[0].items[0].colour").value("RED"))
                .andExpect(jsonPath("$.options[0].pros", hasItem("Includes the red you asked for")))
                .andExpect(jsonPath("$.options[0].cons", hasItem(containsString("nothing here is rain-ready"))))
                .andExpect(jsonPath("$.gaps[0].title", containsString("rain jacket")))
                .andExpect(jsonPath("$.warnings", empty()));
    }

    @Test
    void worksWithoutWeatherAndSaysSo_INT_03() throws Exception {
        mvc.perform(api.asJson(post("/api/v1/outfits/options"), owner, Map.of("occasion", "FORMAL")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city").value(nullValue()))
                .andExpect(jsonPath("$.warnings", empty()))
                .andExpect(jsonPath("$.missingCategories", hasSize(3)))
                .andExpect(jsonPath("$.gaps", hasSize(3)));

        mvc.perform(api.asJson(put("/api/v1/wardrobe/weather-city"), owner, PUNE)).andExpect(status().isOk());
        weather.isUp = false;
        mvc.perform(api.asJson(post("/api/v1/outfits/options"), owner, Map.of()))
                .andExpect(jsonPath("$.weather").value(nullValue()))
                .andExpect(jsonPath("$.warnings[0].code").value("WEATHER_UNAVAILABLE"));
        mvc.perform(api.asJson(post("/api/v1/wardrobe/cities/search"), owner, Map.of("name", "Pune")))
                .andExpect(status().isServiceUnavailable());
        mvc.perform(api.asJson(post("/api/v1/outfits/options"), owner, Map.of("date", "2027-01-20")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theWeatherCityIsPrivateAndCanBeCleared() throws Exception {
        mvc.perform(api.asJson(post("/api/v1/wardrobe/cities/search"), owner, Map.of("name", "Pune")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Pune"));
        mvc.perform(api.asJson(put("/api/v1/wardrobe/weather-city"), owner, PUNE)).andExpect(status().isOk());
        mvc.perform(api.asJson(put("/api/v1/wardrobe/weather-city"), owner,
                        Map.of("name", "Goa", "latitude", 15.3, "longitude", 74.1)))
                .andExpect(jsonPath("$.city.name").value("Goa"));
        mvc.perform(get("/api/v1/wardrobe/weather-city").with(member.auth()))
                .andExpect(jsonPath("$.city").value(nullValue()));
        mvc.perform(delete("/api/v1/wardrobe/weather-city").with(owner.auth())).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/wardrobe/weather-city").with(owner.auth()))
                .andExpect(jsonPath("$.city").value(nullValue()));
    }

    @Test
    void aTripHasAnItineraryAndAPackingList() throws Exception {
        String top = upload("TOP", photo(new Color(0x1D2B50))).get("id").asText();
        upload("BOTTOM", photo(new Color(0x8C8C8F)));
        upload("FOOTWEAR", photo(new Color(0x101012)));

        JsonNode trip = api.read(mvc.perform(api.asJson(post("/api/v1/wardrobe/trips"), owner, Map.of("city", PUNE,
                        "startsOn", "2026-12-12", "endsOn", "2026-12-15", "bag", "BACKPACK",
                        "purposes", List.of("CASUAL", "ETHNIC_FESTIVE"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.days", hasSize(4)))
                .andExpect(jsonPath("$.days[0].weather.source").value("FORECAST"))
                .andExpect(jsonPath("$.days[0].outfit.items", hasSize(3)))
                .andExpect(jsonPath("$.days[2].occasion").value("ETHNIC_FESTIVE"))
                .andExpect(jsonPath("$.days[2].outfit").value(nullValue()))
                .andExpect(jsonPath("$.clothes", hasSize(3)))
                .andExpect(jsonPath("$.essentials", not(empty())))
                .andExpect(jsonPath("$.gaps", not(empty())))
                .andReturn().getResponse());
        String path = "/api/v1/wardrobe/trips/" + trip.get("id").asText();

        mvc.perform(api.asJson(patch(path), owner, Map.of("packedKeys", List.of(top, "CHARGER"),
                        "dayOccasions", List.of("CASUAL", "CASUAL", "CASUAL", "CASUAL"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.packedKeys", hasSize(2)))
                .andExpect(jsonPath("$.days[2].outfit.items", hasSize(3)));
        mvc.perform(api.asJson(patch(path), owner, Map.of("dayOccasions", List.of("CASUAL"))))
                .andExpect(status().isBadRequest());
        mvc.perform(api.asJson(patch(path), owner, Map.of("packedKeys", List.of("<script>"))))
                .andExpect(status().isBadRequest());

        mvc.perform(get(path).with(member.auth())).andExpect(status().isNotFound());
        mvc.perform(delete(path).with(member.auth())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/wardrobe/trips").with(member.auth())).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/v1/wardrobe/trips").with(owner.auth())).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(delete(path).with(owner.auth())).andExpect(status().isNoContent());
        mvc.perform(get(path).with(owner.auth())).andExpect(status().isNotFound());
    }

    @Test
    void theUserPicksWhatToCarryAndPacksTheSuitcase() throws Exception {
        String hoodie = upload("TOP", "HOODIE", photo(new Color(0x101012))).get("id").asText();
        String tee = upload("TOP", "CASUAL_TEE", photo(new Color(0xF0F0F0), new Color(0x90A4AE))).get("id").asText();
        String jeans = upload("BOTTOM", photo(new Color(0x101012))).get("id").asText();
        String shoes = upload("FOOTWEAR", photo(new Color(0x101012))).get("id").asText();
        String path = "/api/v1/wardrobe/trips/" + api.read(mvc.perform(api.asJson(post("/api/v1/wardrobe/trips"), owner,
                        Map.of("city", PUNE, "startsOn", "2026-12-12", "endsOn", "2026-12-13", "bag", "SUITCASE",
                                "purposes", List.of("CASUAL"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.packed").value(false))
                .andReturn().getResponse()).get("id").asText();

        // Pick one day's pieces; nothing else changes about it.
        change(path, Map.of("dayOutfit", Map.of("date", "2026-12-13", "clothingItemIds", List.of(shoes, hoodie, jeans))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days[0].chosen").value(false))
                .andExpect(jsonPath("$.days[1].chosen").value(true))
                .andExpect(jsonPath("$.days[1].outfit.items[*].id", contains(hoodie, jeans, shoes)));
        for (Map<String, Object> wrong : List.<Map<String, Object>>of(
                Map.of("date", "2026-12-13", "clothingItemIds", List.of(hoodie, tee)),
                Map.of("date", "2026-12-14", "clothingItemIds", List.of(hoodie)),
                Map.of("date", "2026-12-13", "clothingItemIds", List.of(UUID.randomUUID())))) {
            change(path, Map.of("dayOutfit", wrong)).andExpect(status().isBadRequest());
        }

        // Leaving the hoodie at home keeps the rest of the pick; without any pieces HOMI suggests again.
        change(path, Map.of("leftOutIds", List.of(hoodie))).andExpect(status().isOk())
                .andExpect(jsonPath("$.leftOut[*].id", contains(hoodie)))
                .andExpect(jsonPath("$.days[1].chosen").value(true))
                .andExpect(jsonPath("$.days[1].outfit.items[*].id", contains(jeans, shoes)))
                .andExpect(jsonPath("$.clothes[*].key", not(hasItem(hoodie))));
        change(path, Map.of("dayOutfit", Map.of("date", "2026-12-13", "clothingItemIds", List.of())))
                .andExpect(jsonPath("$.days[1].chosen").value(false))
                .andExpect(jsonPath("$.days[1].outfit.items[*].id", contains(tee, jeans, shoes)));

        change(path, Map.of("packed", true, "packedKeys", List.of(tee, "CHARGER"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.packed").value(true)).andExpect(jsonPath("$.packedKeys", hasSize(2)));
        mvc.perform(get("/api/v1/wardrobe/trips").with(owner.auth())).andExpect(jsonPath("$[0].packed").value(true));
        change(path, Map.of("leftOutIds", List.of())).andExpect(status().isConflict());
        change(path, Map.of("bag", "DAYPACK")).andExpect(status().isConflict());
        // Ticking still works, and a deleted piece leaves the bag without anything taking its place.
        change(path, Map.of("packedKeys", List.of("CHARGER"))).andExpect(status().isOk());
        mvc.perform(delete("/api/v1/wardrobe/items/" + tee).with(owner.auth())).andExpect(status().isNoContent());
        mvc.perform(get(path).with(owner.auth()))
                .andExpect(jsonPath("$.days[*].outfit.items[*].id", not(hasItem(hoodie))))
                .andExpect(jsonPath("$.days[0].outfit.items", hasSize(2)));

        change(path, Map.of("packed", false, "leftOutIds", List.of())).andExpect(status().isOk())
                .andExpect(jsonPath("$.packed").value(false)).andExpect(jsonPath("$.leftOut", hasSize(0)))
                .andExpect(jsonPath("$.days[0].outfit.items[*].id", hasItem(hoodie)));
    }

    private org.springframework.test.web.servlet.ResultActions change(String path, Map<String, Object> body)
            throws Exception {
        return mvc.perform(api.asJson(patch(path), owner, body));
    }

    @Test
    void tripDatesAreChecked() throws Exception {
        for (List<String> dates : List.of(List.of("2026-12-09", "2026-12-12"), List.of("2026-12-12", "2026-12-11"),
                List.of("2026-12-12", "2027-01-20"))) {
            mvc.perform(api.asJson(post("/api/v1/wardrobe/trips"), owner, Map.of("city", PUNE, "startsOn",
                            dates.get(0), "endsOn", dates.get(1), "bag", "DAYPACK", "purposes", List.of("CASUAL"))))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void leavingTheHouseholdDeletesTripsAndCity() throws Exception {
        mvc.perform(api.asJson(put("/api/v1/wardrobe/weather-city"), member, PUNE)).andExpect(status().isOk());
        mvc.perform(api.asJson(post("/api/v1/wardrobe/trips"), member, Map.of("city", PUNE, "startsOn", "2026-12-12",
                "endsOn", "2026-12-12", "bag", "DAYPACK", "purposes", List.of("CASUAL"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.city.name", startsWith("Pune")));
        int before = rows();

        mvc.perform(post("/api/v1/household/leave").with(member.auth())).andExpect(status().isNoContent());

        assertThat(rows()).isEqualTo(before - 2);
    }

    private int rows() {
        return jdbc.queryForObject("SELECT (SELECT count(*) FROM trips) + (SELECT count(*) FROM weather_cities)",
                Integer.class);
    }

    private JsonNode upload(String category, byte[] photo) throws Exception {
        return upload(category, null, photo);
    }

    private JsonNode upload(String category, String type, byte[] photo) throws Exception {
        var request = multipart("/api/v1/wardrobe/items/from-photo")
                .file(new MockMultipartFile("file", "photo.png", "image/png", photo)).param("category", category);
        if (type != null) {
            request.param("clothingType", type);
        }
        return api.read(mvc.perform(request.with(owner.auth()))
                .andExpect(status().isCreated())
                .andReturn().getResponse());
    }

    private static byte[] photo(Color garment) {
        return photo(garment, new Color(0xF4F4F4));
    }

    /** A JPEG with the garment in the middle of a plain background. */
    private static byte[] photo(Color garment, Color background) {
        BufferedImage image = new BufferedImage(300, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(background);
        graphics.fillRect(0, 0, 300, 400);
        graphics.setColor(garment);
        graphics.fillRect(60, 60, 180, 280);
        graphics.dispose();
        return PhotoPixels.toJpeg(image);
    }

    static class FakeWeather implements WeatherProvider {

        private boolean isUp = true;
        private boolean isWet;

        @Override
        public Map<LocalDate, DayWeather> daily(Place place, LocalDate from, LocalDate to) {
            Map<LocalDate, DayWeather> days = new TreeMap<>();
            for (LocalDate day = from; isUp && !day.isAfter(to); day = day.plusDays(1)) {
                days.put(day, new DayWeather(day, isWet ? Condition.RAIN : Condition.CLEAR, 16, 28, 26,
                        Optional.of(isWet ? 80 : 5), 8, Source.FORECAST));
            }
            return days;
        }

        @Override
        public Optional<List<City>> search(String name) {
            return isUp ? Optional.of(List.of(new City(name, new Place("India", 18.52, 73.85)))) : Optional.empty();
        }
    }

    @TestConfiguration
    static class FakeWeatherConfig {

        @Bean
        @Primary
        FakeWeather fakeWeather() {
            return new FakeWeather();
        }
    }
}

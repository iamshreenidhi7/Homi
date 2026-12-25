package com.homi.wardrobe.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.twice;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import com.homi.wardrobe.application.WeatherProvider.City;
import com.homi.wardrobe.domain.DayWeather;
import com.homi.wardrobe.domain.DayWeather.Condition;
import com.homi.wardrobe.domain.DayWeather.Source;
import com.homi.wardrobe.domain.Place;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** API.md §10.4, INT-03: the weather adapter against recorded answers. */
class OpenMeteoWeatherProviderTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);
    private static final Place MANALI = new Place("Himachal Pradesh, India", 32.2574, 77.17481);

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).ignoreExpectOrder(true).build();
    private final OpenMeteoWeatherProvider provider = new OpenMeteoWeatherProvider(builder.build(),
            new OpenMeteoWeatherProvider.Urls("https://forecast.example", "https://archive.example",
                    "https://cities.example"),
            Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC));

    @Test
    void readsTheForecastOnceAndCachesIt() {
        server.expect(once(), requestTo(allOf(startsWith("https://forecast.example/v1/forecast"),
                        containsString("latitude=32.2574"), containsString("longitude=77.1748"), containsString("start_date=2026-12-10"))))
                .andRespond(withSuccess(daily("2026-12-10", 81, 11.2, 1.1, 8.2, -2.3, 29.9,
                        ",\"precipitation_probability_max\":[100]"), MediaType.APPLICATION_JSON));

        DayWeather day = provider.daily(MANALI, TODAY, TODAY).get(TODAY);

        assertThat(day.condition()).isEqualTo(Condition.RAIN);
        assertThat(day.maxC()).isEqualTo(11);
        assertThat(day.feelsLikeC()).isEqualTo(6);
        assertThat(day.rainChance()).contains(100);
        assertThat(day.source()).isEqualTo(Source.FORECAST);
        assertThat(provider.daily(MANALI, TODAY, TODAY)).containsKey(TODAY);
        server.verify();
    }

    @Test
    void usesLastYearBeyondTheForecast() {
        LocalDate day = LocalDate.of(2027, 2, 1);
        server.expect(requestTo(allOf(startsWith("https://archive.example/v1/archive"),
                        containsString("start_date=2026-02-01"))))
                .andRespond(withSuccess(daily("2026-02-01", 75, 8.4, 0.8, 5.5, -2.2, 20.5, ""),
                        MediaType.APPLICATION_JSON));

        Map<LocalDate, DayWeather> days = provider.daily(MANALI, day, day);

        assertThat(days.get(day).source()).isEqualTo(Source.TYPICAL);
        assertThat(days.get(day).condition()).isEqualTo(Condition.SNOW);
        assertThat(days.get(day).rainChance()).isEmpty();
        assertThat(days.get(day).isWet()).isTrue();
    }

    @Test
    void aFailureIsNoWeather_INT_03() {
        server.expect(twice(), requestTo(startsWith("https://forecast.example"))).andRespond(withServerError());
        server.expect(once(), requestTo(startsWith("https://cities.example"))).andRespond(withTooManyRequests());

        assertThat(provider.daily(MANALI, TODAY, TODAY)).isEmpty();
        assertThat(provider.search("Manali")).isEmpty();
    }

    @Test
    void findsCitiesAndTellsThemApart() {
        server.expect(requestTo(allOf(startsWith("https://cities.example/v1/search"), containsString("name=New%20Delhi"))))
                .andRespond(withSuccess("""
                        {"results":[{"name":"New Delhi","latitude":28.6,"longitude":77.2,"admin1":"Delhi","country":"India"}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(provider.search("New Delhi").orElseThrow())
                .containsExactly(new City("New Delhi", new Place("Delhi, India", 28.6, 77.2)));
    }

    @Test
    void aTraceOfDrizzleIsNotARainyDay() {
        assertThat(OpenMeteoWeatherProvider.condition(51, 0.2)).isEqualTo(Condition.CLOUDY);
        assertThat(OpenMeteoWeatherProvider.condition(63, 12)).isEqualTo(Condition.RAIN);
        assertThat(OpenMeteoWeatherProvider.condition(0, 0)).isEqualTo(Condition.CLEAR);
    }

    private static String daily(String date, int code, double max, double min, double feelsMax, double feelsMin,
                                double rain, String extra) {
        return """
                {"daily":{"time":["%s"],"weather_code":[%d],"temperature_2m_max":[%s],"temperature_2m_min":[%s],
                "apparent_temperature_max":[%s],"apparent_temperature_min":[%s],"precipitation_sum":[%s],
                "wind_speed_10m_max":[5.4]%s}}""".formatted(date, code, max, min, feelsMax, feelsMin, rain, extra);
    }
}

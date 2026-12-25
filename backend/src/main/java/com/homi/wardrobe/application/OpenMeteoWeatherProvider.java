package com.homi.wardrobe.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.homi.wardrobe.domain.DayWeather;
import com.homi.wardrobe.domain.DayWeather.Condition;
import com.homi.wardrobe.domain.DayWeather.Source;
import com.homi.wardrobe.domain.Place;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Open-Meteo adapter (D4, ADR 0032): no key, and only a city's coordinates are sent. Days beyond
 * the forecast use last year's weather on the same date and say so ({@link Source#TYPICAL}).
 * Answers are cached for 30 minutes per city (API.md §10.4). Coordinates keep 4 decimals (about 10 m):
 * in the hills, a kilometre off can be hundreds of metres higher and degrees colder.
 */
class OpenMeteoWeatherProvider implements WeatherProvider {

    /** The forecast covers 16 days; one is left out as the city's date can be a day off ours. */
    static final int FORECAST_DAYS = 14;
    static final Duration CACHE_FOR = Duration.ofMinutes(30);
    /** The archive runs a few days behind. */
    private static final int ARCHIVE_DELAY_DAYS = 7;
    private static final int MAX_CACHED = 500;
    private static final int MAX_CITIES = 6;
    private static final double WET_FROM_MM = 1;
    private static final String DAILY = "weather_code,temperature_2m_max,temperature_2m_min,apparent_temperature_max,"
            + "apparent_temperature_min,precipitation_sum,wind_speed_10m_max";
    private static final Logger log = LoggerFactory.getLogger(OpenMeteoWeatherProvider.class);

    private final RestClient client;
    private final Urls urls;
    private final Clock clock;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    record Urls(String forecast, String archive, String geocoding) {
    }

    private record Cached(Map<LocalDate, DayWeather> days, Instant until) {
    }

    OpenMeteoWeatherProvider(RestClient client, Urls urls, Clock clock) {
        this.client = client;
        this.urls = urls;
        this.clock = clock;
    }

    @Override
    public Map<LocalDate, DayWeather> daily(Place place, LocalDate from, LocalDate to) {
        LocalDate lastForecast = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC).plusDays(FORECAST_DAYS);
        Map<LocalDate, DayWeather> days = new TreeMap<>();
        if (!from.isAfter(lastForecast)) {
            days.putAll(cached(place, from, to.isAfter(lastForecast) ? lastForecast : to, Source.FORECAST));
        }
        if (to.isAfter(lastForecast)) {
            days.putAll(cached(place, from.isAfter(lastForecast) ? from : lastForecast.plusDays(1), to,
                    Source.TYPICAL));
        }
        return days;
    }

    private Map<LocalDate, DayWeather> cached(Place place, LocalDate from, LocalDate to, Source source) {
        String key = "%.4f,%.4f,%s,%s,%s".formatted(place.latitude(), place.longitude(), from, to, source);
        Instant now = clock.instant();
        Cached hit = cache.get(key);
        if (hit != null && hit.until().isAfter(now)) {
            return hit.days();
        }
        Map<LocalDate, DayWeather> days = source == Source.FORECAST ? forecast(place, from, to)
                : typical(place, from, to);
        if (!days.isEmpty()) {
            cache.values().removeIf(entry -> !entry.until().isAfter(now));
            if (cache.size() < MAX_CACHED) {
                cache.put(key, new Cached(days, now.plus(CACHE_FOR)));
            }
        }
        return days;
    }

    private Map<LocalDate, DayWeather> forecast(Place place, LocalDate from, LocalDate to) {
        return fetch(urls.forecast() + "/v1/forecast", place, from, to, DAILY + ",precipitation_probability_max")
                .map(daily -> read(daily, 0, Source.FORECAST)).orElse(Map.of());
    }

    private Map<LocalDate, DayWeather> typical(Place place, LocalDate from, LocalDate to) {
        int years = 1;
        LocalDate lastArchived = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC).minusDays(ARCHIVE_DELAY_DAYS);
        while (to.minusYears(years).isAfter(lastArchived)) {
            years++;
        }
        int back = years;
        return fetch(urls.archive() + "/v1/archive", place, from.minusYears(back), to.minusYears(back), DAILY)
                .map(daily -> read(daily, back, Source.TYPICAL)).orElse(Map.of());
    }

    private Optional<JsonNode> fetch(String url, Place place, LocalDate from, LocalDate to, String fields) {
        return get(url + "?latitude={lat}&longitude={lon}&start_date={from}&end_date={to}&daily={fields}&timezone=auto",
                rounded(place.latitude()), rounded(place.longitude()), from, to, fields).map(body -> body.path("daily"));
    }

    private static double rounded(double degrees) {
        return Math.round(degrees * 10_000) / 10_000.0;
    }

    private static Map<LocalDate, DayWeather> read(JsonNode daily, int yearsBack, Source source) {
        Map<LocalDate, DayWeather> days = new TreeMap<>();
        for (int i = 0; i < daily.path("time").size(); i++) {
            JsonNode high = daily.path("temperature_2m_max").path(i);
            JsonNode low = daily.path("temperature_2m_min").path(i);
            if (!high.isNumber() || !low.isNumber()) {
                continue;
            }
            LocalDate date = LocalDate.parse(daily.path("time").path(i).asText()).plusYears(yearsBack);
            double feelsHigh = daily.path("apparent_temperature_max").path(i).asDouble(high.asDouble());
            double feelsLow = daily.path("apparent_temperature_min").path(i).asDouble(low.asDouble());
            JsonNode chance = daily.path("precipitation_probability_max").path(i);
            Condition condition = condition(daily.path("weather_code").path(i).asInt(),
                    daily.path("precipitation_sum").path(i).asDouble());
            days.put(date, new DayWeather(date, condition, (int) Math.round(low.asDouble()),
                    (int) Math.round(high.asDouble()),
                    // People are out in the day, so nearer the day's high than its low.
                    (int) Math.round(feelsHigh - (feelsHigh - feelsLow) / 4),
                    chance.isNumber() ? Optional.of(chance.asInt()) : Optional.empty(),
                    (int) Math.round(daily.path("wind_speed_10m_max").path(i).asDouble()), source));
        }
        return days;
    }

    /** WMO weather codes. A trace of drizzle does not make a day rainy. */
    static Condition condition(int code, double precipitationMm) {
        if (code >= 95) {
            return Condition.STORM;
        }
        if (code >= 71 && code <= 77 || code == 85 || code == 86) {
            return Condition.SNOW;
        }
        if (code >= 51) {
            return precipitationMm >= WET_FROM_MM ? Condition.RAIN : Condition.CLOUDY;
        }
        if (code == 45 || code == 48) {
            return Condition.FOG;
        }
        return code >= 2 ? Condition.CLOUDY : Condition.CLEAR;
    }

    @Override
    public Optional<List<City>> search(String name) {
        return get(urls.geocoding() + "/v1/search?name={name}&count={count}&language=en&format=json", name, MAX_CITIES)
                .map(body -> {
                    List<City> cities = new ArrayList<>();
                    body.path("results").forEach(result -> cities.add(new City(
                            cut(result.path("name").asText(), Place.MAX_NAME_LENGTH),
                            new Place(region(result), result.path("latitude").asDouble(),
                                    result.path("longitude").asDouble()))));
                    return cities;
                });
    }

    private static String region(JsonNode result) {
        String region = Stream.of("admin1", "country").map(field -> result.path(field).asText(""))
                .filter(value -> !value.isBlank()).collect(Collectors.joining(", "));
        return region.isEmpty() ? null : cut(region, Place.MAX_REGION_LENGTH);
    }

    private static String cut(String value, int length) {
        return value.length() <= length ? value : value.substring(0, length);
    }

    /** Tries twice, because a slow first connection is common; a refusal (4xx) would only be repeated. */
    private Optional<JsonNode> get(String url, Object... variables) {
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                return Optional.ofNullable(client.get().uri(url, variables).retrieve().body(JsonNode.class));
            } catch (RestClientResponseException e) {
                log.warn("The weather service answered {} (try {})", e.getStatusCode().value(), attempt);
                if (e.getStatusCode().is4xxClientError()) {
                    return Optional.empty();
                }
            } catch (RestClientException e) {
                log.warn("The weather service failed: {} (try {})", e.getClass().getSimpleName(), attempt);
            }
        }
        return Optional.empty();
    }
}

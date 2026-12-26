package com.homi.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class RetentionCleanupIntegrationTest extends PostgresIntegrationTest {

    private static final Instant NOW = Instant.parse("2027-03-01T03:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2027, 3, 1);

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private RetentionCleanup cleanup;

    private UUID household;
    private UUID user;

    @BeforeEach
    void createHousehold() {
        household = UUID.randomUUID();
        user = UUID.randomUUID();
        jdbc.sql("INSERT INTO households (id, name, invite_code) VALUES (?, 'Retention test', ?)")
                .params(household, "RT" + (char) ('A' + (int) (Math.random() * 8)) + "XYZ")
                .update();
        jdbc.sql("INSERT INTO users (id, name, email, password_hash) VALUES (?, 'Test user', ?, 'not-a-real-hash')")
                .params(user, user + "@example.com")
                .update();
        jdbc.sql("INSERT INTO household_members (user_id, household_id, role, colour_index) VALUES (?, ?, 'OWNER', 1)")
                .params(user, household)
                .update();
    }

    @Test
    void deletesOnlyNotificationsOlderThan30Days() {
        UUID old = notification(daysAgo(31));
        UUID recent = notification(daysAgo(29));

        Map<String, Integer> deleted = cleanup.run(NOW);

        assertThat(exists("notifications", old)).isFalse();
        assertThat(exists("notifications", recent)).isTrue();
        assertThat(deleted.get("notifications")).isGreaterThanOrEqualTo(1);
    }

    @Test
    void deletesExpiredVoiceCodesAndTokensButKeepsTheLink_ADR_0035() {
        UUID link = UUID.randomUUID();
        jdbc.sql("INSERT INTO voice_links (id, user_id, refresh_token_hash) VALUES (?, ?, ?)")
                .params(link, user, link.toString()).update();
        UUID oldToken = voiceSecret("voice_access_tokens", "link_id, token_hash", link, NOW.minus(Duration.ofDays(2)));
        UUID validToken = voiceSecret("voice_access_tokens", "link_id, token_hash", link, NOW.plusSeconds(60));
        UUID oldCode = voiceSecret("voice_auth_codes", "redirect_uri, user_id, code_hash", user,
                NOW.minus(Duration.ofDays(2)));

        cleanup.run(NOW);

        assertThat(exists("voice_access_tokens", oldToken)).isFalse();
        assertThat(exists("voice_access_tokens", validToken)).isTrue();
        assertThat(exists("voice_auth_codes", oldCode)).isFalse();
        assertThat(exists("voice_links", link)).isTrue();
    }

    private UUID voiceSecret(String table, String columns, UUID owner, Instant expiresAt) {
        UUID id = UUID.randomUUID();
        String redirect = columns.startsWith("redirect_uri") ? "'https://example.com', " : "";
        jdbc.sql("INSERT INTO " + table + " (id, " + columns + ", expires_at) VALUES (?, " + redirect + "?, ?, ?)")
                .params(id, owner, id.toString(), OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC)).update();
        return id;
    }

    @Test
    void deletesPantryLogOlderThan90DaysButKeepsTheItem() {
        UUID ingredient = jdbc.sql("SELECT id FROM ingredients WHERE seed_key = 'rice'").query(UUID.class).single();
        UUID item = UUID.randomUUID();
        jdbc.sql("INSERT INTO pantry_items (id, household_id, ingredient_id, unit) VALUES (?, ?, ?, 'KG')")
                .params(item, household, ingredient).update();
        UUID old = pantryLog(item, daysAgo(91));
        UUID recent = pantryLog(item, daysAgo(89));

        cleanup.run(NOW);

        assertThat(exists("pantry_log", old)).isFalse();
        assertThat(exists("pantry_log", recent)).isTrue();
        assertThat(exists("pantry_items", item)).isTrue();
    }

    @Test
    void deletesOldFinishedTasksButKeepsPendingOnesAndTheLatestOfASeries() {
        UUID oldDone = task("DONE", TODAY.minusDays(100), daysAgo(100), null);
        UUID oldSkipped = task("SKIPPED", TODAY.minusDays(100), null, null);
        UUID oldPending = task("PENDING", TODAY.minusDays(100), null, null);
        UUID recentDone = task("DONE", TODAY.minusDays(10), daysAgo(10), null);
        UUID series = UUID.randomUUID();
        UUID olderInSeries = task("DONE", TODAY.minusDays(120), daysAgo(120), series);
        UUID latestInSeries = task("DONE", TODAY.minusDays(110), daysAgo(110), series);

        cleanup.run(NOW);

        assertThat(exists("tasks", oldDone)).isFalse();
        assertThat(exists("tasks", oldSkipped)).isFalse();
        assertThat(exists("tasks", olderInSeries)).isFalse();
        assertThat(exists("tasks", oldPending)).isTrue();
        assertThat(exists("tasks", recentDone)).isTrue();
        assertThat(exists("tasks", latestInSeries)).isTrue();
    }

    @Test
    void deletesOnlyFinishedMealPlansOlderThan90Days() {
        UUID oldCooked = mealPlan("COOKED", TODAY.minusDays(91));
        UUID oldPlanned = mealPlan("PLANNED", TODAY.minusDays(91));
        UUID recentCooked = mealPlan("COOKED", TODAY.minusDays(30));

        cleanup.run(NOW);

        assertThat(exists("meal_plans", oldCooked)).isFalse();
        assertThat(exists("meal_plans", oldPlanned)).isTrue();
        assertThat(exists("meal_plans", recentCooked)).isTrue();
    }

    @Test
    void deletesRefreshTokensSevenDaysAfterExpiryOrRevocation() {
        UUID expiredLongAgo = refreshToken(daysAgo(30), daysAgo(8), null);
        UUID revokedLongAgo = refreshToken(daysAgo(10), daysAgo(-20), daysAgo(8));
        UUID expiredRecently = refreshToken(daysAgo(30), daysAgo(6), null);
        UUID active = refreshToken(daysAgo(1), daysAgo(-29), null);

        cleanup.run(NOW);

        assertThat(exists("refresh_tokens", expiredLongAgo)).isFalse();
        assertThat(exists("refresh_tokens", revokedLongAgo)).isFalse();
        assertThat(exists("refresh_tokens", expiredRecently)).isTrue();
        assertThat(exists("refresh_tokens", active)).isTrue();
    }

    @Test
    void deletesIdempotencyKeysOlderThan24Hours() {
        insertIdempotencyKey(NOW.minus(25, ChronoUnit.HOURS));
        UUID recent = insertIdempotencyKey(NOW.minus(23, ChronoUnit.HOURS));

        cleanup.run(NOW);

        assertThat(jdbc.sql("SELECT idempotency_key FROM idempotency_keys WHERE user_id = ?")
                .param(user).query(UUID.class).list()).containsExactly(recent);
    }

    @Test
    void deletesInBatchesUntilNothingIsLeft() {
        int rows = RetentionCleanup.BATCH_SIZE + 7;
        jdbc.sql("""
                INSERT INTO notifications (id, household_id, user_id, type, title, dedupe_key, created_at)
                SELECT gen_random_uuid(), ?, ?, 'HOUSEHOLD', 'Old', 'batch-test:' || n, ?
                FROM generate_series(1, ?) AS n""")
                .params(household, user, daysAgo(40), rows)
                .update();

        cleanup.run(NOW);

        assertThat(jdbc.sql("SELECT count(*) FROM notifications WHERE user_id = ?")
                .param(user).query(Integer.class).single()).isZero();
    }

    @Test
    void secondRunDeletesNothing() {
        notification(daysAgo(31));
        cleanup.run(NOW);

        assertThat(cleanup.run(NOW).values()).allMatch(count -> count == 0);
    }

    private static OffsetDateTime daysAgo(int days) {
        return OffsetDateTime.ofInstant(NOW.minus(days, ChronoUnit.DAYS), ZoneOffset.UTC);
    }

    private boolean exists(String table, UUID id) {
        return jdbc.sql("SELECT count(*) FROM " + table + " WHERE id = ?").param(id).query(Integer.class).single() > 0;
    }

    private UUID notification(OffsetDateTime createdAt) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO notifications (id, household_id, user_id, type, title, dedupe_key, created_at)
                VALUES (?, ?, ?, 'HOUSEHOLD', 'Test', ?, ?)""")
                .params(id, household, user, "test:" + id, createdAt)
                .update();
        return id;
    }

    private UUID pantryLog(UUID item, OffsetDateTime createdAt) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO pantry_log (id, household_id, pantry_item_id, change_amount, reason, created_at)
                VALUES (?, ?, ?, 1, 'MANUAL', ?)""")
                .params(id, household, item, createdAt)
                .update();
        return id;
    }

    private UUID task(String status, LocalDate dueDate, OffsetDateTime completedAt, UUID seriesId) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO tasks (id, household_id, user_id, title, due_date, status, completed_at,
                                   recurrence_type, recurrence_weekdays, series_id)
                VALUES (?, ?, ?, 'Test task', ?, ?, ?, ?, NULL, ?)""")
                .params(id, household, user, dueDate, status, completedAt,
                        seriesId == null ? "NONE" : "DAILY", seriesId)
                .update();
        return id;
    }

    private UUID mealPlan(String status, LocalDate plannedDate) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO meal_plans (id, household_id, recipe_name, planned_date, planned_time, servings, status, cooked_at)
                VALUES (?, ?, 'Test meal', ?, '20:00', 2, ?, ?)""")
                .params(id, household, plannedDate, status,
                        "COOKED".equals(status) ? plannedDate.atTime(21, 0).atOffset(ZoneOffset.UTC) : null)
                .update();
        return id;
    }

    private UUID refreshToken(OffsetDateTime createdAt, OffsetDateTime expiresAt, OffsetDateTime revokedAt) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO refresh_tokens (id, user_id, token_hash, family_id, expires_at, revoked_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)""")
                .params(id, user, "hash-" + id, UUID.randomUUID(), expiresAt, revokedAt, createdAt)
                .update();
        return id;
    }

    private UUID insertIdempotencyKey(Instant createdAt) {
        UUID key = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO idempotency_keys (user_id, idempotency_key, endpoint, response_status, created_at)
                VALUES (?, ?, 'POST /test', 201, ?)""")
                .params(user, key, OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC))
                .update();
        return key;
    }
}

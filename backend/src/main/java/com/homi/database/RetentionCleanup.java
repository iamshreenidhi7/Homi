package com.homi.database;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * The retention rules of DATABASE.md §12 (DR-06, DB6 / ADR 0005), as plain SQL.
 *
 * <p>Each rule deletes in batches of at most {@value #BATCH_SIZE} rows per statement to avoid long
 * locks, and repeats until nothing is left. Every rule is idempotent, so a second run in the same
 * day deletes nothing. {@code now} comes from the caller's injected clock (ARCHITECTURE.md §4.6).
 *
 * <p>Scheduling is not done here: the daily cleanup job (ARCHITECTURE.md §4.5) belongs to
 * {@code common} (Person 2) and calls {@link #run(Instant)}. Cloudinary orphans are cleaned by
 * their own job because they need the Cloudinary API, and push subscriptions that FCM reports
 * invalid are deleted by the notifications module when the send fails.
 */
@Component
public class RetentionCleanup {

    static final int BATCH_SIZE = 5_000;

    private final JdbcClient jdbc;

    public RetentionCleanup(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Applies every rule and returns the number of rows deleted per rule, in run order. */
    public Map<String, Integer> run(Instant now) {
        Map<String, Integer> deleted = new LinkedHashMap<>();
        for (Rule rule : rules()) {
            deleted.put(rule.name(), deleteInBatches(rule, now));
        }
        return deleted;
    }

    private int deleteInBatches(Rule rule, Instant now) {
        OffsetDateTime cutoff = OffsetDateTime.ofInstant(now.minus(rule.age()), ZoneOffset.UTC);
        LocalDate cutoffDate = cutoff.toLocalDate();
        String sql = "DELETE FROM " + rule.table() + " WHERE ctid = ANY (ARRAY("
                + "SELECT ctid FROM " + rule.table() + " AS t WHERE " + rule.condition()
                + " LIMIT " + BATCH_SIZE + "))";
        int total = 0;
        int batch;
        do {
            batch = jdbc.sql(sql)
                    .param("cutoff", cutoff)
                    .param("cutoffDate", cutoffDate)
                    .update();
            total += batch;
        } while (batch == BATCH_SIZE);
        return total;
    }

    /**
     * Table names and conditions are constants, never user input. Each condition may use
     * {@code :cutoff} (timestamptz) and {@code :cutoffDate} (date), both {@code now - age} in UTC.
     */
    private static List<Rule> rules() {
        return List.of(
                new Rule("notifications", "notifications", Duration.ofDays(30),
                        "t.created_at < :cutoff"),
                new Rule("rule_executions", "rule_executions", Duration.ofDays(30),
                        "t.created_at < :cutoff"),
                // Cascades to action_batch_changes; pantry_log and rule_executions keep their rows (SET NULL).
                new Rule("action_batches", "action_batches", Duration.ofDays(30),
                        "t.created_at < :cutoff"),
                new Rule("pantry_log", "pantry_log", Duration.ofDays(90),
                        "t.created_at < :cutoff"),
                // Top-level finished tasks (steps cascade). A SKIPPED task has no completed_at, so its
                // due date counts, or its last update when it has neither. The latest occurrence of a
                // recurring series is kept so the next one can be generated.
                new Rule("tasks", "tasks", Duration.ofDays(90), """
                        t.parent_task_id IS NULL
                        AND t.status IN ('DONE', 'SKIPPED')
                        AND COALESCE(t.completed_at, t.due_date::timestamp AT TIME ZONE 'UTC', t.updated_at) < :cutoff
                        AND (t.series_id IS NULL OR t.due_date < (
                            SELECT max(later.due_date) FROM tasks AS later WHERE later.series_id = t.series_id))"""),
                new Rule("chore_occurrences", "chore_occurrences", Duration.ofDays(365),
                        "t.due_date < :cutoffDate"),
                new Rule("meal_plans", "meal_plans", Duration.ofDays(90),
                        "t.status IN ('COOKED', 'CANCELLED') AND t.planned_date < :cutoffDate"),
                new Rule("device_state_log", "device_state_log", Duration.ofDays(30),
                        "t.created_at < :cutoff"),
                new Rule("outfit_wears", "outfit_wears", Duration.ofDays(90),
                        "t.worn_on < :cutoffDate"),
                // Kept for 7 days after expiry or revocation so reuse of a rotated token can still be detected.
                new Rule("refresh_tokens", "refresh_tokens", Duration.ofDays(7),
                        "t.expires_at < :cutoff OR t.revoked_at < :cutoff"),
                new Rule("password_reset_tokens", "password_reset_tokens", Duration.ofDays(1),
                        "t.expires_at < :cutoff OR t.used_at < :cutoff"),
                new Rule("voice_auth_codes", "voice_auth_codes", Duration.ofDays(1),
                        "t.expires_at < :cutoff"),
                new Rule("voice_access_tokens", "voice_access_tokens", Duration.ofDays(1),
                        "t.expires_at < :cutoff"),
                new Rule("idempotency_keys", "idempotency_keys", Duration.ofHours(24),
                        "t.created_at < :cutoff"),
                new Rule("push_subscriptions_unused", "push_subscriptions", Duration.ofDays(90),
                        "COALESCE(t.last_used_at, t.created_at) < :cutoff"));
    }

    private record Rule(String name, String table, Duration age, String condition) { }
}

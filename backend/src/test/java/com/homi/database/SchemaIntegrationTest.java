package com.homi.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Proves the migrations build the DATABASE.md schema and its invariants (§6.2). */
@Transactional
class SchemaIntegrationTest extends PostgresIntegrationTest {

    private static final int TABLE_COUNT = 38;

    @Autowired
    private JdbcTemplate jdbc;

    private UUID userId;
    private UUID householdId;
    private UUID ingredientId;
    private UUID pantryItemId;

    @BeforeEach
    void createHouseholdWithPantryItem() {
        userId = insertUser("asha@example.com");
        householdId = insertHousehold("ABCDE2");
        jdbc.update("INSERT INTO household_members (user_id, household_id, role, colour_index) VALUES (?, ?, 'OWNER', 1)",
                userId, householdId);
        ingredientId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO ingredients (id, household_id, name, category, canonical_unit)
                VALUES (?, ?, 'Test grain', 'GRAINS_PULSES', 'G')""", ingredientId, householdId);
        pantryItemId = UUID.randomUUID();
        jdbc.update("INSERT INTO pantry_items (id, household_id, ingredient_id, unit) VALUES (?, ?, ?, 'G')",
                pantryItemId, householdId, ingredientId);
    }

    @Test
    void createsEveryDocumentedTable() {
        Integer tables = jdbc.queryForObject("""
                SELECT count(*) FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'
                  AND table_name <> 'flyway_schema_history'""", Integer.class);

        assertThat(tables).isEqualTo(TABLE_COUNT);
    }

    @Test
    void rejectsNegativeBatchQuantity_FR_PAN_01() {
        assertThatThrownBy(() -> insertBatch(pantryItemId, householdId, "-1", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsOnlyOneBatchWithoutExpiryPerItem_FR_PAN_04() {
        insertBatch(pantryItemId, householdId, "1", null);

        assertThatThrownBy(() -> insertBatch(pantryItemId, householdId, "2", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsBatchInAnotherHouseholdThanItsItem_FR_HH_05() {
        UUID otherHousehold = insertHousehold("XYZW34");

        assertThatThrownBy(() -> insertBatch(pantryItemId, otherHousehold, "1", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsDuplicateOpenShoppingEntryButAllowsOneAfterBuying_FR_SHOP_03() {
        insertShoppingItem(false);
        insertShoppingItem(true);

        assertThatThrownBy(() -> insertShoppingItem(false)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsChoreAssignedToNonMember_FR_CHORE_01() {
        UUID outsider = insertUser("ravi@example.com");

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO chores (id, household_id, title, recurrence_type, start_date, assignee_user_id)
                VALUES (?, ?, 'Water plants', 'DAILY', DATE '2026-12-10', ?)""", UUID.randomUUID(), householdId, outsider))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsNotificationLinksOutsideTheApp() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO notifications (id, household_id, user_id, type, title, link_path, dedupe_key)
                VALUES (?, ?, ?, 'LOW_STOCK', 'Rice is low', '//example.com/x', 'test-key')""",
                UUID.randomUUID(), householdId, userId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsAmbiguousInviteCodeCharacters_FR_HH_02() {
        assertThatThrownBy(() -> insertHousehold("ABCDE0")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsMealPlanMarkedCookedWithoutTimestamp() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO meal_plans (id, household_id, recipe_name, planned_date, planned_time, servings, status)
                VALUES (?, ?, 'Dal', DATE '2026-12-10', TIME '20:00', 2, 'COOKED')""", UUID.randomUUID(), householdId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void grantsApplicationRoleDataAccessButNotMigrationHistoryWrites_DB7() {
        assertThat(hasTablePrivilege("homi_app", "pantry_items", "INSERT")).isTrue();
        assertThat(hasTablePrivilege("homi_app", "flyway_schema_history", "SELECT")).isTrue();
        assertThat(hasTablePrivilege("homi_app", "flyway_schema_history", "INSERT")).isFalse();
    }

    @Test
    void readOnlyRoleCannotReadSecrets_DATABASE_10() {
        assertThat(hasTablePrivilege("homi_readonly", "pantry_items", "SELECT")).isTrue();
        assertThat(hasTablePrivilege("homi_readonly", "refresh_tokens", "SELECT")).isFalse();
        assertThat(hasTablePrivilege("homi_readonly", "push_subscriptions", "SELECT")).isFalse();
        assertThat(jdbc.queryForObject("SELECT has_column_privilege('homi_readonly', 'users', 'password_hash', 'SELECT')",
                Boolean.class)).isFalse();
        assertThat(jdbc.queryForObject("SELECT has_column_privilege('homi_readonly', 'users', 'name', 'SELECT')",
                Boolean.class)).isTrue();
    }

    private UUID insertUser(String email) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, name, email, password_hash) VALUES (?, 'Test user', ?, 'not-a-real-hash')", id, email);
        return id;
    }

    private UUID insertHousehold(String inviteCode) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO households (id, name, invite_code) VALUES (?, 'Test home', ?)", id, inviteCode);
        return id;
    }

    private void insertBatch(UUID itemId, UUID batchHouseholdId, String quantity, java.sql.Date expiry) {
        jdbc.update("""
                INSERT INTO pantry_batches (id, household_id, pantry_item_id, quantity, expiry_date)
                VALUES (?, ?, ?, ?::numeric, ?)""", UUID.randomUUID(), batchHouseholdId, itemId, quantity, expiry);
    }

    private void insertShoppingItem(boolean bought) {
        jdbc.update("""
                INSERT INTO shopping_items (id, household_id, ingredient_id, bought, bought_at)
                VALUES (?, ?, ?, ?, CASE WHEN ? THEN now() END)""",
                UUID.randomUUID(), householdId, ingredientId, bought, bought);
    }

    private boolean hasTablePrivilege(String role, String table, String privilege) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT has_table_privilege(?, ?, ?)", Boolean.class, role, table, privilege));
    }
}

-- US-15, ADR 0035: a reminder can also be sent at the due time itself (offset 0).
ALTER TABLE tasks DROP CONSTRAINT ck_tasks__reminder_offset_minutes;
ALTER TABLE tasks ADD CONSTRAINT ck_tasks__reminder_offset_minutes
    CHECK (reminder_offset_minutes IN (0, 5, 15, 30, 60));

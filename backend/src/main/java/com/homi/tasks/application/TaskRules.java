package com.homi.tasks.application;

import com.homi.common.error.FieldError;
import com.homi.common.error.ValidationException;
import com.homi.common.time.Recurrence;
import com.homi.tasks.domain.TaskSchedule;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Cross-field validation of a task's final state (API.md §7.4), mirroring the {@code tasks} check
 * constraints so users get field errors instead of database errors.
 */
final class TaskRules {

    private TaskRules() {
    }

    static void validate(LocalDate dueDate, LocalTime dueTime, Integer reminderOffset, Recurrence recurrence,
                         int stepCount) {
        List<FieldError> errors = new ArrayList<>();
        if (dueTime != null && dueDate == null) {
            errors.add(new FieldError("dueTime", "MUST_MATCH", "A due time needs a due date."));
        }
        if (reminderOffset != null && !TaskSchedule.REMINDER_OFFSETS.contains(reminderOffset)) {
            errors.add(new FieldError("reminderOffsetMinutes", "INVALID_VALUE", "Choose 0, 5, 15, 30 or 60 minutes."));
        } else if (reminderOffset != null && dueTime == null) {
            errors.add(new FieldError("reminderOffsetMinutes", "MUST_MATCH", "A reminder needs a due time."));
        }
        recurrence.invalidField().ifPresent(field ->
                errors.add(new FieldError("recurrence." + field, "INVALID_VALUE", "This value doesn't match the repeat type.")));
        if (recurrence.isRecurring() && dueDate == null) {
            errors.add(new FieldError("dueDate", "REQUIRED", "A repeating task needs a start date."));
        }
        if (stepCount > TaskSteps.MAX_STEPS) {
            errors.add(new FieldError("steps", "OUT_OF_RANGE", "A task can have at most 20 steps."));
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }
}

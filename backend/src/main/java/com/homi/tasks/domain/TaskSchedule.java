package com.homi.tasks.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;

/** Pure time rules for tasks: reminder instants, overdue state and smart rescheduling. */
public final class TaskSchedule {

    /** US-15: allowed reminder offsets, 0 being at the due time; 15 is the default when a due time is set. */
    public static final Set<Integer> REMINDER_OFFSETS = Set.of(0, 5, 15, 30, 60);
    public static final int DEFAULT_REMINDER_OFFSET = 15;
    public static final int AT_DUE_TIME = 0;
    /** FR-INT-05: "Later today" uses 30-minute slots and none at or after 22:00. */
    static final Duration SLOT = Duration.ofMinutes(30);
    static final LocalTime LAST_SLOT_END = LocalTime.of(22, 0);

    private TaskSchedule() {
    }

    /** Due date + time − offset in the household timezone ({@code tasks.remind_at}). */
    public static Optional<Instant> remindAt(LocalDate dueDate, LocalTime dueTime, Integer offsetMinutes, ZoneId zone) {
        if (dueDate == null || dueTime == null || offsetMinutes == null) {
            return Optional.empty();
        }
        return Optional.of(dueDate.atTime(dueTime).atZone(zone).minusMinutes(offsetMinutes).toInstant());
    }

    /** A pending task is overdue once its date has passed, or its due time today has passed. */
    public static boolean isOverdue(TaskStatus status, LocalDate dueDate, LocalTime dueTime, LocalDateTime now) {
        if (status != TaskStatus.PENDING || dueDate == null) {
            return false;
        }
        if (dueDate.isBefore(now.toLocalDate())) {
            return true;
        }
        return dueDate.equals(now.toLocalDate()) && dueTime != null && dueTime.isBefore(now.toLocalTime());
    }

    /**
     * FR-INT-05: the next 30-minute slot after {@code now} with no task due in it, ending by 22:00.
     *
     * @param busyTimes due times of the user's other tasks today
     */
    public static Optional<LocalTime> laterToday(LocalTime now, Collection<LocalTime> busyTimes) {
        LocalTime slot = firstSlotAfter(now);
        while (slot != null && !slot.plus(SLOT).isAfter(LAST_SLOT_END)) {
            LocalTime start = slot;
            boolean busy = busyTimes.stream()
                    .anyMatch(time -> !time.isBefore(start) && time.isBefore(start.plus(SLOT)));
            if (!busy) {
                return Optional.of(slot);
            }
            slot = slot.plus(SLOT);
        }
        return Optional.empty();
    }

    private static LocalTime firstSlotAfter(LocalTime now) {
        int minutes = now.getHour() * 60 + now.getMinute() + 1;
        int rounded = ((minutes + 29) / 30) * 30;
        return rounded >= 24 * 60 ? null : LocalTime.of(rounded / 60, rounded % 60);
    }
}

package com.homi.tasks.application;

import com.homi.household.application.HouseholdTime;
import com.homi.common.time.Recurrence;
import com.homi.tasks.domain.StepLocking;
import com.homi.tasks.domain.Task;
import com.homi.tasks.domain.TaskSchedule;
import com.homi.tasks.domain.TaskSource;
import com.homi.tasks.persistence.TaskRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implements the tasks module's public interfaces for other modules. */
@Service
class TaskModuleInterfaces implements TaskQueryService, TaskCommandService {

    private final TaskRepository tasks;
    private final HouseholdTime householdTime;

    TaskModuleInterfaces(TaskRepository tasks, HouseholdTime householdTime) {
        this.tasks = tasks;
        this.householdTime = householdTime;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskSummary> findOverdue(UUID householdId, UUID userId, LocalDateTime now) {
        return tasks.findPendingDueOnOrBefore(householdId, userId, now.toLocalDate()).stream()
                .filter(task -> TaskSchedule.isOverdue(task.getStatus(), task.getDueDate(), task.getDueTime(), now))
                .sorted(Comparator.comparing(Task::getPriority, Comparator.reverseOrder())
                        .thenComparing(Task::getDueDate)
                        .thenComparing(Task::getDueTime, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(TaskModuleInterfaces::summary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskSummary> findDueWithin(UUID householdId, UUID userId, LocalDateTime now, Duration window) {
        LocalDateTime end = now.plus(window);
        return tasks.findPendingDueOnOrBefore(householdId, userId, end.toLocalDate()).stream()
                .filter(task -> task.getDueTime() != null)
                .filter(task -> {
                    LocalDateTime due = task.getDueDate().atTime(task.getDueTime());
                    return !due.isBefore(now) && !due.isAfter(end);
                })
                .sorted(Comparator.comparing(task -> task.getDueDate().atTime(task.getDueTime())))
                .map(TaskModuleInterfaces::summary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskSummary> findDueOn(UUID householdId, UUID userId, LocalDateTime now) {
        return tasks.findPendingDueOnOrBefore(householdId, userId, now.toLocalDate()).stream()
                .filter(task -> task.getDueDate().equals(now.toLocalDate()))
                .sorted(Comparator.comparing(Task::getDueTime, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Task::getPriority, Comparator.reverseOrder()))
                .map(TaskModuleInterfaces::summary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<NextStep> findNextUnlockedSteps(UUID householdId, UUID userId) {
        List<Task> parents = tasks.findPendingWithSteps(householdId, userId);
        if (parents.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<Task>> stepsByParent = tasks.findByParentTaskIdInOrderByStepOrderAsc(
                        parents.stream().map(Task::getId).toList()).stream()
                .collect(Collectors.groupingBy(step -> step.getParentTaskId().orElseThrow()));
        return parents.stream()
                .flatMap(parent -> nextStep(parent, stepsByParent.getOrDefault(parent.getId(), List.of())).stream())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, UUID> findCookingTaskIds(UUID householdId, UUID userId, Collection<UUID> mealPlanIds) {
        if (mealPlanIds.isEmpty()) {
            return Map.of();
        }
        return tasks.findByHouseholdIdAndUserIdAndMealPlanIdIn(householdId, userId, mealPlanIds).stream()
                .collect(Collectors.toMap(task -> task.getMealPlanId().orElseThrow(), Task::getId,
                        (first, second) -> first));
    }

    @Override
    @Transactional
    public UUID createRuleTask(RuleTask request) {
        return createOnce(request, TaskSource.RULE);
    }

    @Override
    @Transactional
    public UUID createReminderTask(ReminderTask request) {
        return createOnce(new RuleTask(request.householdId(), request.userId(), request.sourceKey(), request.title(),
                request.dueDate(), request.dueTime(), TaskSchedule.AT_DUE_TIME, null), TaskSource.MANUAL);
    }

    private UUID createOnce(RuleTask request, TaskSource source) {
        Optional<Task> existing = tasks.findBySourceKey(request.sourceKey());
        if (existing.isPresent()) {
            return existing.get().getId();
        }
        TaskRules.validate(request.dueDate(), request.dueTime(), request.reminderOffsetMinutes(), Recurrence.NONE, 0);
        Task task = Task.topLevel(request.householdId(), request.userId(), request.title(), source);
        task.schedule(request.dueDate(), request.dueTime(), request.reminderOffsetMinutes(),
                householdTime.zone(request.householdId()));
        task.linkToRule(request.sourceKey(), request.mealPlanId());
        tasks.save(task);
        return task.getId();
    }

    @Override
    @Transactional
    public List<UUID> deleteByMealPlan(UUID householdId, UUID mealPlanId) {
        List<Task> cookingTasks = tasks.findByHouseholdIdAndMealPlanId(householdId, mealPlanId);
        tasks.deleteAll(cookingTasks);
        return cookingTasks.stream().map(Task::getId).toList();
    }

    private static Optional<NextStep> nextStep(Task parent, List<Task> stepsInOrder) {
        int open = StepLocking.firstOpen(stepsInOrder.stream().map(Task::getStatus).toList());
        // "In progress" means at least one step is done and at least one is still open
        if (open <= 0) {
            return Optional.empty();
        }
        Task step = stepsInOrder.get(open);
        return Optional.of(new NextStep(parent.getId(), parent.getTitle(), step.getId(), step.getTitle()));
    }

    private static TaskSummary summary(Task task) {
        return new TaskSummary(task.getId(), task.getTitle(), task.getDueDate(), task.getDueTime(),
                task.getPriority().name());
    }
}

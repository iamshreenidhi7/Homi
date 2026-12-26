package com.homi.voice.application;

import com.homi.household.application.HouseholdTime;
import com.homi.pantry.application.PantryQueryService;
import com.homi.pantry.application.PantryQueryService.IngredientRef;
import com.homi.shopping.application.ShoppingCommandService;
import com.homi.shopping.application.ShoppingCommandService.AddOutcome;
import com.homi.shopping.application.ShoppingCommandService.AddRequest;
import com.homi.shopping.application.ShoppingSource;
import com.homi.tasks.application.TaskCommandService;
import com.homi.tasks.application.TaskQueryService;
import com.homi.tasks.application.TaskQueryService.TaskSummary;
import com.homi.voice.domain.SpokenText;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** The three voice commands, on top of the public interfaces of tasks, shopping and pantry (API.md §9.1). */
@Component
class VoiceCommands {

    static final int MAX_TASK_TITLE = 120;
    static final int MAX_ITEM_NAME = 60;
    /** Longer lists are hard to follow by ear. */
    static final int MAX_SPOKEN_TASKS = 5;

    private final TaskCommandService taskCommands;
    private final TaskQueryService taskQueries;
    private final ShoppingCommandService shopping;
    private final PantryQueryService pantry;
    private final HouseholdTime householdTime;

    VoiceCommands(TaskCommandService taskCommands, TaskQueryService taskQueries, ShoppingCommandService shopping,
                  PantryQueryService pantry, HouseholdTime householdTime) {
        this.taskCommands = taskCommands;
        this.taskQueries = taskQueries;
        this.shopping = shopping;
        this.pantry = pantry;
        this.householdTime = householdTime;
    }

    /** @param sourceKey unique per request, so a request that Alexa repeats changes nothing */
    record Speaker(UUID householdId, UUID userId, String sourceKey) {
    }

    /** Without a day, the reminder is for the next time the clock shows {@code timeValue}. */
    AlexaResponse addReminder(Speaker speaker, String title, String dateValue, String timeValue) {
        if (title.isEmpty()) {
            return AlexaResponse.askFor("task", "What should I remind you about?");
        }
        LocalDateTime now = householdTime.now(speaker.householdId());
        Optional<LocalDate> date = SpokenText.parseDate(dateValue);
        if (!dateValue.isEmpty() && date.filter(day -> !day.isBefore(now.toLocalDate())).isEmpty()) {
            return AlexaResponse.askFor("date", "Which day should I remind you?");
        }
        Optional<LocalTime> time = SpokenText.parseTime(timeValue);
        if (time.isEmpty()) {
            return AlexaResponse.askFor("time", "What time should I remind you?");
        }
        LocalDate day = date.orElseGet(() ->
                time.get().isAfter(now.toLocalTime()) ? now.toLocalDate() : now.toLocalDate().plusDays(1));
        if (!day.atTime(time.get()).isAfter(now)) {
            return AlexaResponse.askFor("time", "That time has already passed. What time should I remind you?");
        }
        taskCommands.createReminderTask(new TaskCommandService.ReminderTask(speaker.householdId(), speaker.userId(),
                speaker.sourceKey(), capitalised(title, MAX_TASK_TITLE), day, time.get()));
        return AlexaResponse.say("Okay. HOMI will remind you " + SpokenText.day(day, now.toLocalDate()) + " at "
                + SpokenText.time(time.get()) + ": " + title + ".");
    }

    AlexaResponse addShoppingItem(Speaker speaker, String item) {
        if (item.isEmpty()) {
            return AlexaResponse.askFor("item", "What should I add to your shopping list?");
        }
        Optional<IngredientRef> known = findIngredient(speaker.householdId(), item);
        AddOutcome outcome = shopping.addOrMerge(speaker.householdId(), speaker.userId(), new AddRequest(
                known.map(IngredientRef::id).orElse(null),
                known.isPresent() ? null : capitalised(item, MAX_ITEM_NAME),
                null, null, ShoppingSource.MANUAL, null, speaker.sourceKey()));
        return AlexaResponse.say(outcome.result() == AddOutcome.Result.MERGED
                ? "Your shopping list already has " + item + "."
                : "I added " + item + " to your shopping list.");
    }

    AlexaResponse todaysTasks(Speaker speaker) {
        LocalDateTime now = householdTime.now(speaker.householdId());
        List<TaskSummary> overdue = taskQueries.findOverdue(speaker.householdId(), speaker.userId(), now);
        Set<UUID> overdueIds = overdue.stream().map(TaskSummary::taskId).collect(Collectors.toSet());
        List<TaskSummary> today = taskQueries.findDueOn(speaker.householdId(), speaker.userId(), now).stream()
                .filter(task -> !overdueIds.contains(task.taskId()))
                .toList();
        String speech = today.isEmpty() ? "You have nothing " + (overdue.isEmpty() ? "" : "else ") + "to do today."
                : "You have " + count(today.size(), "task") + " to do today: " + spoken(today) + ".";
        if (!overdue.isEmpty()) {
            speech = "You have " + count(overdue.size(), "overdue task") + ": " + spoken(overdue) + ". " + speech;
        }
        return AlexaResponse.say(speech);
    }

    /** Matches the catalogue by name, singular or plural, so "tomatoes" is the pantry's Tomato. */
    private Optional<IngredientRef> findIngredient(UUID householdId, String item) {
        Set<String> spoken = forms(item);
        return pantry.catalogue(householdId).stream()
                .filter(ingredient -> forms(ingredient.name()).stream().anyMatch(spoken::contains))
                .findFirst();
    }

    private static Set<String> forms(String name) {
        String lower = name.strip().toLowerCase(Locale.ROOT);
        String withoutS = lower.length() > 3 && lower.endsWith("s") ? lower.substring(0, lower.length() - 1) : lower;
        String withoutEs = lower.length() > 4 && lower.endsWith("es") ? lower.substring(0, lower.length() - 2) : lower;
        return Set.copyOf(List.of(lower, withoutS, withoutEs));
    }

    private static String spoken(List<TaskSummary> tasks) {
        return SpokenText.list(tasks.stream()
                .map(task -> task.title() + (task.dueTime() == null ? "" : " at " + SpokenText.time(task.dueTime())))
                .toList(), MAX_SPOKEN_TASKS);
    }

    private static String count(int number, String noun) {
        return number + " " + noun + (number == 1 ? "" : "s");
    }

    private static String capitalised(String spoken, int maxLength) {
        String cut = spoken.length() > maxLength ? spoken.substring(0, maxLength).strip() : spoken;
        return cut.substring(0, 1).toUpperCase(Locale.ROOT) + cut.substring(1);
    }
}

package ca.bradj.questown.town.quests.paths;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The rules a path file's {@code when} conditions must pass. */
final class PathConditionsValidator {

    private PathConditionsValidator() {
    }

    static List<String> errors(
            QuestPath path,
            QuestPath.Batch batch
    ) {
        List<String> errors = new ArrayList<>(
                conditionErrors(path, batch, batch.when())
        );
        for (QuestPath.Step s : batch.quests()) {
            errors.addAll(conditionErrors(path, batch, s.when()));
        }
        couldPostEmptyError(path, batch).ifPresent(errors::add);
        return errors;
    }

    private static Optional<String> couldPostEmptyError(
            QuestPath path,
            QuestPath.Batch batch
    ) {
        boolean everyQuestConditional = batch.quests().stream()
                .noneMatch(s -> PathConditions.ALWAYS.equals(s.when()));
        if (batch.quests().isEmpty() || !everyQuestConditional) {
            return Optional.empty();
        }
        return Optional.of(path.batchTag(batch) + ": every quest has a"
                + " \"when\", so the batch could post with no quests");
    }

    private static List<String> conditionErrors(
            QuestPath path,
            QuestPath.Batch own,
            PathConditions when
    ) {
        String where = path.batchTag(own);
        List<String> errors = new ArrayList<>();
        if (when.villagersAtLeast() < 0) {
            errors.add(where + ": villagers_at_least is below 0");
        }
        if (when.bedsShortAtLeast() < 0) {
            errors.add(where + ": beds_short_at_least is below 0");
        }
        when.villagerOnRoot()
                .filter(r -> r.isBlank() || r.contains("/"))
                .ifPresent(r -> errors.add(where + ": villager_on_root"
                        + " wants a job root, got " + r));
        return errors;
    }
}

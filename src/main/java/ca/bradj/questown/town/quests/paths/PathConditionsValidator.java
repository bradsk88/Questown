package ca.bradj.questown.town.quests.paths;

import java.util.ArrayList;
import java.util.List;

/** The rules a path file's {@code when} conditions must pass. */
final class PathConditionsValidator {

    private PathConditionsValidator() {
    }

    static List<String> errors(
            QuestPath path,
            QuestPath.Batch batch
    ) {
        String where = path.batchTag(batch);
        PathConditions when = batch.when();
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

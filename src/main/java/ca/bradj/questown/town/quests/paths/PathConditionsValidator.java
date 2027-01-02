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
        return errors;
    }
}

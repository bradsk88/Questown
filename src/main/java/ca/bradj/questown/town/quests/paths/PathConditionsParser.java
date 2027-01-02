package ca.bradj.questown.town.quests.paths;

import com.google.gson.JsonObject;

import java.util.Set;

/** Reads a batch's or a quest's {@code when}. */
final class PathConditionsParser {

    private static final Set<String> KEYS = Set.of(
            "villagers_at_least",
            "villager_on_root",
            "beds_short_at_least"
    );

    private PathConditionsParser() {
    }

    /** {@link PathConditions#ALWAYS} when {@code json} has no "when". */
    static PathConditions whenOf(
            String where,
            JsonObject json
    ) {
        if (!json.has("when")) {
            return PathConditions.ALWAYS;
        }
        JsonObject when = PathJson.object(json, "when");
        PathJson.rejectUnknownKeys(where, "when", when, KEYS);
        return new PathConditions(
                PathJson.countOrZero(when, "villagers_at_least"),
                PathJson.optionalString(when, "villager_on_root"),
                PathJson.countOrZero(when, "beds_short_at_least")
        );
    }
}

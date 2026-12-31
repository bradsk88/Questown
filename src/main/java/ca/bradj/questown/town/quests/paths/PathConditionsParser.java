package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Optional;
import java.util.Set;

/** Reads a batch's or a quest's {@code when}. */
final class PathConditionsParser {

    private static final Set<String> KEYS = Set.of(
            "villagers_at_least",
            "villager_on_root",
            "quests_done",
            "beds_short_at_least"
    );

    private PathConditionsParser() {
    }

    /** {@link PathConditions#ALWAYS} when {@code json} has no "when". */
    static PathConditions whenOf(
            String pathId,
            String where,
            JsonObject json
    ) {
        if (!json.has("when")) {
            return PathConditions.ALWAYS;
        }
        JsonObject when = QuestPathParser.object(json, "when");
        rejectUnknownKeys(where, when);
        return new PathConditions(
                count(when, "villagers_at_least"),
                optionalString(when, "villager_on_root"),
                questsDone(pathId, where, when),
                count(when, "beds_short_at_least")
        );
    }

    /** A misspelt key would otherwise hold always, and post too early. */
    private static void rejectUnknownKeys(String where, JsonObject when) {
        for (String key : when.keySet()) {
            if (!KEYS.contains(key)) {
                throw new IllegalArgumentException(where + ": unknown"
                        + " \"when\" key " + key + "; known: " + KEYS);
            }
        }
    }

    private static int count(JsonObject when, String key) {
        return when.has(key) ? when.get(key).getAsInt() : 0;
    }

    private static Optional<String> optionalString(
            JsonObject when,
            String key
    ) {
        if (!when.has(key)) {
            return Optional.empty();
        }
        return Optional.of(QuestPathParser.string(when, key));
    }

    private static ImmutableList<QuestPath.QuestRef> questsDone(
            String pathId,
            String where,
            JsonObject when
    ) {
        if (!when.has("quests_done")) {
            return ImmutableList.of();
        }
        ImmutableList.Builder<QuestPath.QuestRef> refs =
                ImmutableList.builder();
        for (JsonElement e : QuestPathParser.array(when, "quests_done")) {
            refs.add(questRef(pathId, where, e.getAsJsonObject()));
        }
        return refs.build();
    }

    private static QuestPath.QuestRef questRef(
            String pathId,
            String where,
            JsonObject json
    ) {
        return new QuestPath.QuestRef(
                pathId,
                QuestPathParser.string(json, "batch"),
                QuestPathParser.stepWithDefaultFlavorText(where, json)
        );
    }
}

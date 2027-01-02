package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Set;

/** Reads a batch's or a quest's {@code when}. */
final class PathConditionsParser {

    private static final Set<String> KEYS = Set.of(
            "villagers_at_least",
            "villager_on_root",
            "quests_done",
            "beds_short_at_least"
    );

    /**
     * A {@code quests_done} entry names its batch and the quest as that
     * batch asks for it, without the quest's flavor text or {@code when}.
     */
    private static final Set<String> QUEST_REF_KEYS =
            ImmutableSet.<String>builder()
                    .add("batch", "count", "at", "from")
                    .addAll(QuestPathParser.kindKeys())
                    .build();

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
        JsonObject when = PathJson.object(json, "when");
        PathJson.rejectUnknownKeys(where, "when", when, KEYS);
        return new PathConditions(
                PathJson.countOrZero(when, "villagers_at_least"),
                PathJson.optionalString(when, "villager_on_root"),
                questsDone(pathId, where, when),
                PathJson.countOrZero(when, "beds_short_at_least")
        );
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
        for (JsonElement e : PathJson.array(when, "quests_done")) {
            JsonObject ref = PathJson.objectIn(where, "quests_done", e);
            refs.add(questRef(pathId, where, ref));
        }
        return refs.build();
    }

    private static QuestPath.QuestRef questRef(
            String pathId,
            String where,
            JsonObject json
    ) {
        PathJson.rejectUnknownKeys(where, "quests_done", json, QUEST_REF_KEYS);
        return new QuestPath.QuestRef(
                pathId,
                PathJson.string(json, "batch"),
                QuestPathParser.questAskedFor(where, json)
        );
    }
}

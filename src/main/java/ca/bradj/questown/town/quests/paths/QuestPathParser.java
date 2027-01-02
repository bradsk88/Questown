package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Reads one path file. Each quest names exactly one {@link QuestPath.Kind}
 * by its key, with an optional {@code flavor_text}. An upgrade also names
 * the room it is built up from with {@code from}.
 */
public final class QuestPathParser {

    private static final ImmutableMap<String, QuestPath.Kind> KIND_BY_KEY =
            Arrays.stream(QuestPath.Kind.values()).collect(
                    ImmutableMap.toImmutableMap(
                            QuestPath.Kind::jsonKey,
                            Function.identity()
                    )
            );

    private static final ImmutableMap<String, QuestPath.StepFlag> FLAG_BY_KEY =
            ImmutableMap.of(
                    "holds_arrivals", QuestPath.StepFlag.HOLDS_ARRIVALS,
                    "ends_board_bubble", QuestPath.StepFlag.ENDS_BOARD_BUBBLE
            );

    private QuestPathParser() {
    }

    public static QuestPath parse(JsonObject json) {
        String id = PathJson.string(json, "id");
        ImmutableList.Builder<QuestPath.Batch> batches =
                ImmutableList.builder();
        for (JsonElement e : PathJson.array(json, "batches")) {
            batches.add(batch(id, PathJson.objectIn(id, "batches", e)));
        }
        return new QuestPath(id, batches.build());
    }

    static Set<String> kindKeys() {
        return KIND_BY_KEY.keySet();
    }

    /**
     * A quest by what it asks for: its kind, id, count or level, and the
     * room an upgrade starts from. Its flavor text and {@code when} are
     * left out.
     */
    static QuestPath.Step questAskedFor(String where, JsonObject json) {
        QuestPath.Step step = stepWithoutFlavorText(where, json);
        if (!json.has("from")) {
            return step;
        }
        return step.withFrom(string(where, json, "from"));
    }

    private static QuestPath.Batch batch(String pathId, JsonObject json) {
        String id = PathJson.string(json, "id");
        String where = QuestPath.tag(pathId, id);
        return new QuestPath.Batch(
                id,
                opensAfter(where, json),
                PathJson.isTrue(json, "arrival"),
                PathJson.trueUnlessFalse(json, "onboarding_flag"),
                PathJson.optionalString(json, "camp_nights_until"),
                PathConditionsParser.whenOf(pathId, where, json),
                BatchOutcomesParser.rewardOf(where, json),
                BatchOutcomesParser.onPostOf(where, json),
                quests(pathId, where, json)
        );
    }

    private static ImmutableList<String> opensAfter(
            String where,
            JsonObject json
    ) {
        ImmutableList.Builder<String> opensAfter = ImmutableList.builder();
        if (!json.has("opens_after")) {
            return opensAfter.build();
        }
        for (JsonElement e : PathJson.array(json, "opens_after")) {
            opensAfter.add(PathJson.stringIn(where, "opens_after", e));
        }
        return opensAfter.build();
    }

    private static ImmutableList<QuestPath.Step> quests(
            String pathId,
            String where,
            JsonObject json
    ) {
        ImmutableList.Builder<QuestPath.Step> quests = ImmutableList.builder();
        for (JsonElement e : PathJson.array(json, "quests")) {
            JsonObject quest = PathJson.objectIn(where, "quests", e);
            quests.add(step(pathId, where, quest));
        }
        return quests.build();
    }

    private static QuestPath.Step step(
            String pathId,
            String where,
            JsonObject json
    ) {
        QuestPath.Step step = questAskedFor(where, json)
                .withWhen(PathConditionsParser.whenOf(pathId, where, json))
                .withFlags(flags(json));
        if (!json.has("flavor_text")) {
            return step;
        }
        return step.withFlavorText(string(where, json, "flavor_text"));
    }

    private static ImmutableSet<QuestPath.StepFlag> flags(JsonObject json) {
        return FLAG_BY_KEY.entrySet().stream()
                .filter(e -> PathJson.isTrue(json, e.getKey()))
                .map(Map.Entry::getValue)
                .collect(ImmutableSet.toImmutableSet());
    }

    private static QuestPath.Step stepWithoutFlavorText(
            String where,
            JsonObject json
    ) {
        List<String> keys = KIND_BY_KEY.keySet().stream()
                .filter(json::has)
                .toList();
        if (keys.size() != 1) {
            String known = String.join(", ", KIND_BY_KEY.keySet());
            throw new IllegalArgumentException(where
                    + ": a quest needs exactly one of " + known
                    + ": " + json);
        }
        String key = keys.get(0);
        QuestPath.Kind kind = KIND_BY_KEY.get(key);
        return new QuestPath.Step(
                kind,
                string(where, json, key),
                count(where, kind, json)
        );
    }

    private static int count(
            String where,
            QuestPath.Kind kind,
            JsonObject json
    ) {
        return switch (kind) {
            case ITEM, LOOT -> json.has("count")
                    ? json.get("count").getAsInt()
                    : 1;
            case LEVEL -> levelToReach(where, json);
            case ROOM, ROOM_FOR_JOB, UPGRADE, JOB_CHANGE, SKILL,
                    WORK_REQUEST -> 1;
        };
    }

    private static int levelToReach(String where, JsonObject json) {
        if (!json.has("at")) {
            throw new IllegalArgumentException(
                    where + ": a level quest needs \"at\": " + json
            );
        }
        return json.get("at").getAsInt();
    }

    private static String string(String where, JsonObject json, String key) {
        try {
            return PathJson.string(json, key);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    where + ": " + ex.getMessage(), ex
            );
        }
    }
}

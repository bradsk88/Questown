package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Arrays;
import java.util.List;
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

    private QuestPathParser() {
    }

    public static QuestPath parse(JsonObject json) {
        String id = string(json, "id");
        ImmutableList.Builder<QuestPath.Batch> batches = ImmutableList.builder();
        for (JsonElement e : array(json, "batches")) {
            batches.add(batch(id, e.getAsJsonObject()));
        }
        return new QuestPath(id, batches.build());
    }

    private static QuestPath.Batch batch(String pathId, JsonObject json) {
        String id = string(json, "id");
        ImmutableList.Builder<String> opensAfter = ImmutableList.builder();
        if (json.has("opens_after")) {
            array(json, "opens_after").forEach(e -> opensAfter.add(e.getAsString()));
        }
        boolean arrival = json.has("arrival") && json.get("arrival").getAsBoolean();
        ImmutableList.Builder<QuestPath.Step> quests = ImmutableList.builder();
        for (JsonElement e : array(json, "quests")) {
            quests.add(step(pathId + "/" + id, e.getAsJsonObject()));
        }
        return new QuestPath.Batch(id, opensAfter.build(), arrival, quests.build());
    }

    private static QuestPath.Step step(String where, JsonObject json) {
        QuestPath.Step step = stepWithoutFlavorText(where, json);
        if (json.has("from")) {
            step = step.withFrom(string(where, json, "from"));
        }
        if (!json.has("flavor_text")) {
            return step;
        }
        return step.withFlavorText(string(where, json, "flavor_text"));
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
            return string(json, key);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    where + ": " + ex.getMessage(), ex
            );
        }
    }

    private static String string(JsonObject json, String key) {
        if (!json.has(key)) {
            throw new IllegalArgumentException("missing \"" + key + "\" in " + json);
        }
        if (!json.get(key).isJsonPrimitive()
                || !json.get(key).getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException(
                    "\"" + key + "\" is not a string in " + json
            );
        }
        return json.get(key).getAsString();
    }

    private static JsonArray array(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonArray()) {
            throw new IllegalArgumentException("missing array \"" + key + "\" in " + json);
        }
        return json.getAsJsonArray(key);
    }
}

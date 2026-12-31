package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Reads one path file. Each quest names exactly one {@link QuestPath.Kind}
 * by its key, with an optional {@code flavor_text}.
 */
public final class QuestPathParser {

    private static final ImmutableMap<String, QuestPath.Kind> KIND_BY_KEY =
            ImmutableMap.<String, QuestPath.Kind>builder()
                    .put("room", QuestPath.Kind.ROOM)
                    .put("room_for_job", QuestPath.Kind.ROOM_FOR_JOB)
                    .put("upgrade", QuestPath.Kind.UPGRADE)
                    .put("job_change", QuestPath.Kind.JOB_CHANGE)
                    .put("skill", QuestPath.Kind.SKILL)
                    .put("item", QuestPath.Kind.ITEM)
                    .put("loot", QuestPath.Kind.LOOT)
                    .put("level", QuestPath.Kind.LEVEL)
                    .put("work_request", QuestPath.Kind.WORK_REQUEST)
                    .build();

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
        String where = pathId + "/" + id;
        return new QuestPath.Batch(
                id,
                opensAfter(json),
                isTrue(json, "arrival"),
                PathConditionsParser.whenOf(pathId, where, json),
                BatchOutcomesParser.rewardOf(where, json),
                BatchOutcomesParser.onPostOf(where, json),
                quests(pathId, where, json)
        );
    }

    private static ImmutableList<String> opensAfter(JsonObject json) {
        ImmutableList.Builder<String> opensAfter = ImmutableList.builder();
        if (json.has("opens_after")) {
            array(json, "opens_after").forEach(e -> opensAfter.add(e.getAsString()));
        }
        return opensAfter.build();
    }

    private static ImmutableList<QuestPath.Step> quests(
            String pathId,
            String where,
            JsonObject json
    ) {
        ImmutableList.Builder<QuestPath.Step> quests = ImmutableList.builder();
        for (JsonElement e : array(json, "quests")) {
            quests.add(step(pathId, where, e.getAsJsonObject()));
        }
        return quests.build();
    }

    private static QuestPath.Step step(
            String pathId,
            String where,
            JsonObject json
    ) {
        QuestPath.Step step = stepWithDefaultFlavorText(where, json)
                .withWhen(PathConditionsParser.whenOf(pathId, where, json));
        if (json.has("from")) {
            step = step.withFrom(string(json, "from"));
        }
        if (!json.has("flavor_text")) {
            return step;
        }
        return step.withFlavorText(string(json, "flavor_text"));
    }

    static QuestPath.Step stepWithDefaultFlavorText(
            String where,
            JsonObject json
    ) {
        List<String> keys = KIND_BY_KEY.keySet().stream()
                .filter(json::has)
                .toList();
        if (keys.size() != 1) {
            String known = String.join(", ", KIND_BY_KEY.keySet());
            throw new IllegalArgumentException(where + ": a quest needs"
                    + " exactly one of " + known + ": " + json);
        }
        String key = keys.get(0);
        QuestPath.Kind kind = KIND_BY_KEY.get(key);
        return new QuestPath.Step(
                kind,
                string(json, key),
                amount(where, kind, json)
        );
    }

    private static int amount(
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

    static String string(JsonObject json, String key) {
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

    static JsonArray array(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonArray()) {
            throw new IllegalArgumentException("missing array \"" + key + "\" in " + json);
        }
        return json.getAsJsonArray(key);
    }

    static Optional<String> optionalString(JsonObject json, String key) {
        if (!json.has(key)) {
            return Optional.empty();
        }
        return Optional.of(string(json, key));
    }

    static boolean isTrue(JsonObject json, String key) {
        return json.has(key) && json.get(key).getAsBoolean();
    }

    static int countOrZero(JsonObject json, String key) {
        return json.has(key) ? json.get(key).getAsInt() : 0;
    }

    /** Fails on a key {@code known} lacks, so a misspelt key is not lost. */
    static void rejectUnknownKeys(
            String where,
            String name,
            JsonObject json,
            Set<String> known
    ) {
        for (String key : json.keySet()) {
            if (!known.contains(key)) {
                throw new IllegalArgumentException(where + ": unknown \""
                        + name + "\" key " + key + "; known: " + known);
            }
        }
    }

    static JsonObject object(JsonObject json, String key) {
        if (!json.get(key).isJsonObject()) {
            throw new IllegalArgumentException(
                    "\"" + key + "\" is not an object in " + json
            );
        }
        return json.getAsJsonObject(key);
    }
}

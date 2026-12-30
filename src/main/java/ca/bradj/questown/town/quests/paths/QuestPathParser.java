package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Reads one path file. Each quest has one of {@code room},
 * {@code room_for_job}, {@code job_change}, {@code item} or {@code loot}
 * (with {@code count}), {@code skill}, {@code level} (with {@code at}), and
 * an optional {@code flavor_text}.
 */
public final class QuestPathParser {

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
        QuestPath.Step step = stepWithDefaultFlavorText(where, json);
        if (!json.has("flavor_text")) {
            return step;
        }
        return step.withFlavorText(string(json, "flavor_text"));
    }

    private static QuestPath.Step stepWithDefaultFlavorText(
            String where,
            JsonObject json
    ) {
        if (json.has("room")) {
            return new QuestPath.Step(QuestPath.Kind.ROOM, string(json, "room"), 1);
        }
        if (json.has("room_for_job")) {
            String job = string(json, "room_for_job");
            return new QuestPath.Step(QuestPath.Kind.JOB_ROOM, job, 1);
        }
        if (json.has("job_change")) {
            return new QuestPath.Step(QuestPath.Kind.JOB_CHANGE, string(json, "job_change"), 1);
        }
        if (json.has("skill")) {
            return new QuestPath.Step(QuestPath.Kind.SKILL, string(json, "skill"), 1);
        }
        if (json.has("item")) {
            int count = json.has("count") ? json.get("count").getAsInt() : 1;
            return new QuestPath.Step(QuestPath.Kind.ITEM, string(json, "item"), count);
        }
        if (json.has("loot")) {
            int count = json.has("count") ? json.get("count").getAsInt() : 1;
            return new QuestPath.Step(QuestPath.Kind.LOOT, string(json, "loot"), count);
        }
        if (json.has("level")) {
            if (!json.has("at")) {
                throw new IllegalArgumentException(where + ": a level quest needs \"at\": " + json);
            }
            return new QuestPath.Step(QuestPath.Kind.LEVEL, string(json, "level"), json.get("at").getAsInt());
        }
        throw new IllegalArgumentException(where + ": a quest needs one of"
                + " room, room_for_job, job_change, skill, item, loot, level: "
                + json);
    }

    private static String string(JsonObject json, String key) {
        if (!json.has(key)) {
            throw new IllegalArgumentException("missing \"" + key + "\" in " + json);
        }
        if (!json.get(key).isJsonPrimitive()) {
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

package ca.bradj.questown.town.quests.paths;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.util.GsonHelper;

import java.util.Optional;
import java.util.Set;

/**
 * Reads the values of a path file. A value of the wrong type fails, naming
 * its key, instead of reading as false or 0.
 */
final class PathJson {

    private PathJson() {
    }

    static String string(JsonObject json, String key) {
        if (!json.has(key)) {
            throw new IllegalArgumentException(
                    "missing \"" + key + "\" in " + json
            );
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
            throw new IllegalArgumentException(
                    "missing array \"" + key + "\" in " + json
            );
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
        return json.has(key) && booleanAt(json, key);
    }

    /** True when {@code key} is absent: it names a default that is on. */
    static boolean trueUnlessFalse(JsonObject json, String key) {
        return !json.has(key) || booleanAt(json, key);
    }

    private static boolean booleanAt(JsonObject json, String key) {
        if (!json.get(key).isJsonPrimitive()
                || !json.get(key).getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException(
                    "\"" + key + "\" is not true or false in " + json
            );
        }
        return json.get(key).getAsBoolean();
    }

    static int countOrZero(JsonObject json, String key) {
        return GsonHelper.getAsInt(json, key, 0);
    }

    static JsonObject object(JsonObject json, String key) {
        return GsonHelper.getAsJsonObject(json, key);
    }

    /** {@code element}, an entry of {@code key}'s array, as an object. */
    static JsonObject objectIn(String where, String key, JsonElement element) {
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException(where + ": \"" + key
                    + "\" entries are objects, got " + element);
        }
        return element.getAsJsonObject();
    }

    /** {@code element}, an entry of {@code key}'s array, as a string. */
    static String stringIn(String where, String key, JsonElement element) {
        if (!element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException(where + ": \"" + key
                    + "\" entries are strings, got " + element);
        }
        return element.getAsString();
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
}

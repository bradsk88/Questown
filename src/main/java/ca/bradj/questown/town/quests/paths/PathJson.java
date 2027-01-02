package ca.bradj.questown.town.quests.paths;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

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

    static boolean isTrue(JsonObject json, String key) {
        if (!json.has(key)) {
            return false;
        }
        if (!json.get(key).isJsonPrimitive()
                || !json.get(key).getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException(
                    "\"" + key + "\" is not true or false in " + json
            );
        }
        return json.get(key).getAsBoolean();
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
}

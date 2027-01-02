package ca.bradj.questown.town.quests.paths;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

/** The rules a path file's {@code when} must pass before it loads. */
class PathConditionsValidatorTest {

    private static final String FARM = "{\"room\": \"questown:farm\"}";
    private static QuestPath parse(String json) {
        return QuestPathParser.parse(
                new Gson().fromJson(json, JsonObject.class)
        );
    }

    /** Batch {@code a} asks for {@code aQuest}; batch {@code b} waits. */
    private static List<String> errors(String aQuest, String bWhen) {
        return QuestPathValidator.errors(parse("""
                {"id": "x", "batches": [
                  {"id": "a", "quests": [%s]},
                  {"id": "b", "opens_after": ["a"], "when": %s,
                   "quests": [{"room": "questown:bedroom"}]}]}"""
                .formatted(aQuest, bWhen)));
    }

    @Test
    void aNegativeVillagerCount_wouldAlwaysOpenTheBatch() {
        List<String> errors = errors(FARM, """
                {"villagers_at_least": -1}""");

        Assertions.assertTrue(errors.stream()
                .anyMatch(e -> e.contains("below 0")));
    }
}

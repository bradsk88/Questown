package ca.bradj.questown.town.quests.paths;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Reading a path file's {@code when}, on a batch. */
class PathConditionsParserTest {

    private static QuestPath parse(String json) {
        return QuestPathParser.parse(
                new Gson().fromJson(json, JsonObject.class)
        );
    }

    private static QuestPath withSecondBatchWhen(String whenJson) {
        return parse("""
                {"id": "x", "batches": [
                  {"id": "cook", "quests": [{"job_change": "cook/extract"}]},
                  {"id": "next", "when": %s,
                   "quests": [{"room": "questown:bedroom"}]}]}"""
                .formatted(whenJson));
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', value = {
            "{\"villagers_at_lest\": 2}"
                    + "| a misspelt key would post the batch early",
            "{\"villagers_at_least\": \"two\"}"
                    + "| a count that is not a number would read as 0"
    })
    void parse_rejectsAWhenItCannotHonour(String whenJson, String reason) {
        Assertions.assertThrows(
                RuntimeException.class,
                () -> withSecondBatchWhen(whenJson),
                reason
        );
    }
}

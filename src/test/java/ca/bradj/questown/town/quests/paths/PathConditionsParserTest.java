package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;

/** Reading a path file's {@code when}, on a batch or on a quest. */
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

    @Test
    void parse_readsABatchsWhen_everyKey_soAFileCanGateOnTownState() {
        QuestPath p = withSecondBatchWhen("""
                {"villagers_at_least": 2,
                 "villager_on_root": "cook",
                 "quests_done": [{"batch": "cook",
                                  "job_change": "cook/extract"}],
                 "beds_short_at_least": 1}""");

        Assertions.assertEquals(
                new PathConditions(
                        2, Optional.of("cook"),
                        ImmutableList.of(PathConditionsTest.COOK_JOB_CHANGE),
                        1
                ),
                p.batches().get(1).when()
        );
    }

    @Test
    void parse_readsAQuestsWhen_apartFromItsBatchs() {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [
                  {"room": "questown:farm"},
                  {"room": "questown:bedroom",
                   "when": {"beds_short_at_least": 1}}]}]}""");
        QuestPath.Batch a = p.batches().get(0);

        Assertions.assertEquals(PathConditions.ALWAYS, a.when());
        Assertions.assertEquals(
                PathConditions.ALWAYS, a.quests().get(0).when()
        );
        Assertions.assertEquals(
                PathConditionsTest.bedsShortAtLeast(1),
                a.quests().get(1).when()
        );
    }

    @Test
    void parse_readsAnUpgradeRefsFrom_soItNamesTheQuestAsItsBatchDoes() {
        QuestPath p = withSecondBatchWhen("""
                {"quests_done": [{"batch": "cook",
                                  "upgrade": "questown:big_farm",
                                  "from": "questown:farm"}]}""");

        QuestPath.QuestRef ref = p.batches().get(1).when().questsDone().get(0);

        Assertions.assertEquals(
                Optional.of("questown:farm"), ref.quest().from()
        );
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', value = {
            "{\"villagers_at_lest\": 2}"
                    + "| a misspelt key would post the batch early",
            "{\"quests_done\": [{\"batch\": \"cook\", \"job_change\":"
                    + " \"cook/extract\", \"flavor_text\": \"hi\"}]}"
                    + "| nothing shows a ref's flavor text",
            "{\"quests_done\": [{\"batch\": \"cook\", \"job_change\":"
                    + " \"cook/extract\", \"when\": {}}]}"
                    + "| nothing holds a ref's own when",
            "{\"quests_done\": [\"cook\"]}"
                    + "| a ref names its quest, not just its batch",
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

package ca.bradj.questown.town.quests.paths;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class QuestPathParserTest {

    private static QuestPath parse(String json) {
        JsonObject file = new Gson().fromJson(json, JsonObject.class);
        return QuestPathParser.parse(file);
    }

    private static QuestPath.Step onlyStep(String questJson) {
        return parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [%s]}]}"""
                .formatted(questJson)).batches().get(0).quests().get(0);
    }

    @Test
    void parse_readsFlavorText_soTheFileCanReplaceTheDefaultText() {
        QuestPath.Step step = onlyStep("""
                {"loot": "minecraft:coal", "count": 3,
                 "flavor_text": "Dig some coal."}""");

        Assertions.assertEquals(
                new QuestPath.Step(QuestPath.Kind.LOOT, "minecraft:coal", 3)
                        .withFlavorText("Dig some coal."),
                step
        );
    }

    @Test
    void parse_leavesFlavorTextEmpty_soTheQuestKeepsItsDefaultText() {
        QuestPath.Step step = onlyStep("""
                {"job_change": "crafter/stick"}""");

        Assertions.assertTrue(step.flavorText().isEmpty());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "a list as flavor text is not shown as text"
                    + " | {\"loot\": \"minecraft:coal\","
                    + " \"flavor_text\": [\"Dig.\"]}",
            "a number as flavor text is a typo, not text"
                    + " | {\"loot\": \"minecraft:coal\","
                    + " \"flavor_text\": 5}",
            "a quest with two kinds would silently drop one"
                    + " | {\"room\": \"questown:farm\","
                    + " \"skill\": \"miner/coal\"}",
    })
    void parse_rejectsAMalformedQuest_soTheLoaderSkipsTheFile(
            String reason,
            String questJson
    ) {
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> onlyStep(questJson),
                reason
        );
    }

    @Test
    void parse_readsARoomForJob_soADataPackThatMovesTheJobMovesTheQuest() {
        QuestPath.Step step = onlyStep("""
                {"room_for_job": "miner/coal"}""");

        Assertions.assertEquals(
                new QuestPath.Step(
                        QuestPath.Kind.ROOM_FOR_JOB,
                        "miner/coal",
                        1
                ),
                step
        );
    }
}

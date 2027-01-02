package ca.bradj.questown.town.quests.paths;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/** Reading a path file's quests: flavor text and job rooms. */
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

    @Test
    void parse_rejectsANonStringFlavorText_soTheLoaderSkipsTheFile() {
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> onlyStep("""
                        {"loot": "minecraft:coal", "flavor_text": ["Dig."]}""")
        );
    }

    @Test
    void parse_rejectsANumberAsFlavorText_soATypoIsNotShownAsText() {
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> onlyStep("""
                        {"loot": "minecraft:coal", "flavor_text": 5}""")
        );
    }

    @Test
    void parse_rejectsAQuestWithTwoKinds_soNeitherIsSilentlyDropped() {
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> onlyStep("""
                        {"room": "questown:farm", "skill": "miner/coal"}""")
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

    @Test
    void validator_flagsARoomForJobThatNamesNoJob_sinceItNeedsRootSlashJob() {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [
                  {"room_for_job": "miner"}]}]}""");

        Assertions.assertTrue(QuestPathValidator.errors(p).stream()
                .anyMatch(e -> e.contains("root/job")));
    }
}

package ca.bradj.questown.town.quests.paths;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

/** Reading a path file's quests: their kinds, flavor text and job rooms. */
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

    static Stream<Arguments> stepsByKind() {
        return Stream.of(
                Arguments.of(
                        "an upgrade keeps the room it is built up from",
                        """
                        {"upgrade": "questown:store_room_medium",
                         "from": "questown:store_room"}""",
                        new QuestPath.Step(
                                QuestPath.Kind.UPGRADE,
                                "questown:store_room_medium",
                                1
                        ).withFrom("questown:store_room")
                ),
                Arguments.of(
                        "a skill on a bare root asks for any of its skills",
                        """
                        {"skill": "cook"}""",
                        new QuestPath.Step(QuestPath.Kind.SKILL, "cook", 1)
                ),
                Arguments.of(
                        "a work request asks for the town's first one",
                        """
                        {"work_request": "first"}""",
                        new QuestPath.Step(
                                QuestPath.Kind.WORK_REQUEST,
                                "first",
                                1
                        )
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stepsByKind")
    void parse_readsEachKindByItsKey_soOnboardingQuestsCanLiveInAFile(
            String reason,
            String questJson,
            QuestPath.Step expected
    ) {
        Assertions.assertEquals(expected, onlyStep(questJson), reason);
    }

    static Stream<Arguments> invalidSteps() {
        return Stream.of(
                Arguments.of(
                        // no "from": nothing says which room to build up
                        """
                        {"upgrade": "questown:big_bedroom"}""",
                        "needs \"from\""
                ),
                Arguments.of(
                        // "from" on a plain room would be silently ignored
                        """
                        {"room": "questown:bedroom",
                         "from": "questown:empty_room"}""",
                        "only for an upgrade"
                ),
                Arguments.of(
                        // only the town's first work request is a quest
                        """
                        {"work_request": "second"}""",
                        "work_request wants"
                ),
                Arguments.of(
                        // a skill id is a root or a root/job, never deeper
                        """
                        {"skill": "crafter/stick/extra"}""",
                        "root or root/job"
                )
        );
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("invalidSteps")
    void validator_flagsAMisshapenStep_soTheLoaderSkipsTheFile(
            String questJson,
            String expectedError
    ) {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [%s]}]}"""
                .formatted(questJson));

        List<String> errors = QuestPathValidator.errors(p);

        Assertions.assertTrue(
                errors.stream().anyMatch(e -> e.contains(expectedError)),
                errors.toString()
        );
    }

    @Test
    void validator_acceptsEachNewKindWellFormed_soShippedFilesCanUseThem() {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [
                  {"upgrade": "questown:big_bedroom",
                   "from": "questown:bedroom"},
                  {"skill": "cook"},
                  {"work_request": "first"}]}]}""");

        Assertions.assertEquals(List.of(), QuestPathValidator.errors(p));
    }
}

package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableSet;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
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

    private static QuestPath.Batch firstBatch(String batchKeys) {
        return parse("""
                {"id": "x", "batches": [
                  {"id": "a", %s "quests": [{"room": "questown:farm"}]},
                  {"id": "b", "opens_after": ["a"],
                   "quests": [{"room": "questown:bakery"}]}]}"""
                .formatted(batchKeys)).batches().get(0);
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

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "absent, so curated batches stay onboarding quests | '' | true",
            "off, as for the campfire | \"onboarding_flag\": false, | false",
            "on, as written | \"onboarding_flag\": true, | true"
    })
    void parse_readsOnboardingFlag_defaultingOn(
            String reason,
            String batchKeys,
            boolean expected
    ) {
        Assertions.assertEquals(
                expected, firstBatch(batchKeys).onboardingFlag(), reason
        );
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "named, as the batch that ends them"
                    + " | \"camp_nights_until\": \"b\", | b",
            "absent, so the batch starts no camp nights | '' |"
    })
    void parse_readsCampNightsUntil(
            String reason,
            String batchKeys,
            String expected
    ) {
        Assertions.assertEquals(
                Optional.ofNullable(expected),
                firstBatch(batchKeys).campNightsUntil(),
                reason
        );
    }

    static Stream<Arguments> questFlags() {
        return Stream.of(
                Arguments.of(
                        "arrivals wait on the raw-food quest",
                        "\"holds_arrivals\": true",
                        ImmutableSet.of(QuestPath.StepFlag.HOLDS_ARRIVALS)
                ),
                Arguments.of(
                        "the board bubble ends with the first request",
                        "\"ends_board_bubble\": true",
                        ImmutableSet.of(QuestPath.StepFlag.ENDS_BOARD_BUBBLE)
                ),
                Arguments.of(
                        "a flag written false is not set",
                        "\"holds_arrivals\": false",
                        ImmutableSet.of()
                ),
                Arguments.of(
                        "no flag key, as for most quests",
                        "\"count\": 1",
                        ImmutableSet.of()
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("questFlags")
    void parse_setsAQuestFlagOnlyWhenWrittenTrue(
            String reason,
            String flagKey,
            ImmutableSet<QuestPath.StepFlag> expected
    ) {
        QuestPath.Step step = onlyStep(
                "{\"loot\": \"minecraft:beef\", %s}".formatted(flagKey)
        );

        Assertions.assertEquals(expected, step.flags(), reason);
    }

    static Stream<Arguments> nonBooleanFlags() {
        return Stream.of(
                Arguments.of("a quest flag written as a number", """
                        {"id": "x", "batches": [{"id": "a", "quests": [
                          {"loot": "minecraft:beef",
                           "holds_arrivals": 1}]}]}"""),
                Arguments.of("an onboarding flag written as text", """
                        {"id": "x", "batches": [{"id": "a",
                          "onboarding_flag": "no",
                          "quests": [{"room": "questown:farm"}]}]}""")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nonBooleanFlags")
    void parse_rejectsAFlagThatIsNotABoolean_soATypoCannotReadAsFalse(
            String reason,
            String pathJson
    ) {
        Assertions.assertThrows(
                IllegalArgumentException.class, () -> parse(pathJson), reason
        );
    }
}

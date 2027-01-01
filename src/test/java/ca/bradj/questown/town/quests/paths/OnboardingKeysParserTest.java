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

import java.util.Optional;
import java.util.stream.Stream;

/**
 * The keys the onboarding file needs beyond the curated paths': whether a
 * batch's quests are onboarding quests, the camp-ready nights, and what a
 * quest means to arrivals and the job board.
 */
class OnboardingKeysParserTest {

    private static QuestPath parse(String json) {
        return QuestPathParser.parse(new Gson().fromJson(
                json, JsonObject.class
        ));
    }

    private static QuestPath.Batch firstBatch(String batchKeys) {
        return parse("""
                {"id": "x", "batches": [
                  {"id": "a", %s "quests": [{"room": "questown:farm"}]},
                  {"id": "b", "opens_after": ["a"],
                   "quests": [{"room": "questown:bakery"}]}]}"""
                .formatted(batchKeys)).batches().get(0);
    }

    private static QuestPath.Step onlyStep(String questJson) {
        return parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [%s]}]}"""
                .formatted(questJson)).batches().get(0).quests().get(0);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "absent, so curated batches stay onboarding quests | | true",
            "off, as for the campfire | \"onboarding_flag\": false, | false",
            "on, as written | \"onboarding_flag\": true, | true"
    })
    void parse_readsOnboardingFlag_defaultingOn(
            String reason,
            String batchKeys,
            boolean expected
    ) {
        String keys = batchKeys == null ? "" : batchKeys;

        Assertions.assertEquals(
                expected, firstBatch(keys).onboardingFlag(), reason
        );
    }

    @Test
    void parse_readsCampNightsUntil_asTheBatchThatEndsThem() {
        QuestPath.Batch batch = firstBatch("\"camp_nights_until\": \"b\",");

        Assertions.assertEquals(Optional.of("b"), batch.campNightsUntil());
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
    void parse_readsAQuestsFlags(
            String reason,
            String flagKey,
            ImmutableSet<QuestPath.StepFlag> expected
    ) {
        QuestPath.Step step = onlyStep(
                "{\"loot\": \"minecraft:beef\", %s}".formatted(flagKey)
        );

        Assertions.assertEquals(expected, step.flags(), reason);
    }

    @Test
    void parse_rejectsAQuestFlagThatIsNotABoolean_soItCannotReadAsFalse() {
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> onlyStep("""
                        {"loot": "minecraft:beef", "holds_arrivals": 1}""")
        );
    }

    @Test
    void parse_rejectsAnOnboardingFlagThatIsNotABoolean() {
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> firstBatch("\"onboarding_flag\": \"no\",")
        );
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "a batch the path lacks | nowhere",
            "its own batch, whose nights would never end | a"
    })
    void validator_flagsCampNightsUntil_thatNamesNoOtherBatch(
            String reason,
            String until
    ) {
        QuestPath path = parse("""
                {"id": "x", "batches": [
                  {"id": "a", "camp_nights_until": "%s",
                   "quests": [{"room": "questown:farm"}]}]}"""
                .formatted(until));

        Assertions.assertTrue(
                QuestPathValidator.errors(path).stream()
                        .anyMatch(e -> e.contains("camp_nights_until")),
                reason
        );
    }

    @Test
    void validator_passesCampNightsUntil_anotherBatch() {
        QuestPath path = parse("""
                {"id": "x", "batches": [
                  {"id": "a", "camp_nights_until": "b",
                   "quests": [{"room": "questown:farm"}]},
                  {"id": "b", "quests": [{"room": "questown:bakery"}]}]}""");

        Assertions.assertEquals(
                java.util.List.of(), QuestPathValidator.errors(path)
        );
    }
}

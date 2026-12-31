package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

/** The rules a batch's {@code reward} and {@code on_post} must pass. */
class BatchOutcomesValidatorTest {

    private static List<String> errors(String batchKeys) {
        return QuestPathValidator.errors(new QuestPath("x", ImmutableList.of(
                BatchOutcomesParserTest.onlyBatch(batchKeys)
        )));
    }

    static Stream<Arguments> invalidOutcomes() {
        return Stream.of(
                Arguments.of("\"reward\": {\"grant_bop\": -1},",
                        "reward grant_bop is below 0"),
                Arguments.of("\"on_post\": {\"grant_bop\": -1},",
                        "on_post grant_bop is below 0"),
                Arguments.of("\"arrival\": true, \"reward\": {},",
                        "needs a visitor"),
                Arguments.of("\"on_post\": {\"triggers\": [\"chapter_9\"]},",
                        "unknown trigger chapter_9"),
                Arguments.of("\"on_post\": {\"message\": \" \"},",
                        "blank on_post message"),
                Arguments.of("\"on_post\": {\"path_toast\": {\"name\": \"k\","
                                + " \"icon\": \"cooked_mutton\"}},",
                        "namespaced item id, got cooked_mutton"),
                Arguments.of("\"on_post\": {\"path_toast\": {\"name\": \"k\","
                                + " \"icon\": \"minecraft:Cooked Mutton\"}},",
                        "namespaced item id, got minecraft:Cooked Mutton")
        );
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("invalidOutcomes")
    void validator_flagsAnOutcomeThatCannotHappenAsWritten(
            String batchKeys,
            String expectedError
    ) {
        List<String> errors = errors(batchKeys);

        Assertions.assertTrue(
                errors.stream().anyMatch(e -> e.contains(expectedError)),
                errors.toString()
        );
    }

    @Test
    void validator_acceptsAnArrivalWhoseRewardBringsTheVisitor() {
        Assertions.assertEquals(List.of(), errors("""
                "arrival": true,
                "reward": {"visitor": "next_morning"},
                "on_post": {"triggers": ["chapter_2"]},"""));
    }
}

package ca.bradj.questown.town.quests.paths;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

/** The shape rules each quest of a path file must pass before it loads. */
class QuestPathValidatorTest {

    private static QuestPath parse(String json) {
        return QuestPathParser.parse(
                new Gson().fromJson(json, JsonObject.class)
        );
    }

    static Stream<Arguments> invalidSteps() {
        return Stream.of(
                Arguments.of(
                        """
                        {"upgrade": "questown:big_bedroom"}""",
                        "needs \"from\""
                ),
                Arguments.of(
                        """
                        {"room": "questown:bedroom",
                         "from": "questown:empty_room"}""",
                        "only for an upgrade"
                ),
                Arguments.of(
                        """
                        {"room": "questown:bedroom",
                         "from": "questown:Empty Room"}""",
                        "only for an upgrade"
                ),
                Arguments.of(
                        """
                        {"upgrade": "questown:big_bedroom",
                         "from": "questown:Empty Room"}""",
                        "is not a room id"
                ),
                Arguments.of(
                        """
                        {"work_request": "second"}""",
                        "work_request wants"
                ),
                Arguments.of(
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
    void validator_acceptsCampNightsUntilNamingAnotherBatch_sinceItEndsThem() {
        QuestPath path = parse("""
                {"id": "x", "batches": [
                  {"id": "a", "camp_nights_until": "b",
                   "quests": [{"room": "questown:farm"}]},
                  {"id": "b", "quests": [{"room": "questown:bakery"}]}]}""");

        Assertions.assertEquals(List.of(), QuestPathValidator.errors(path));
    }
}

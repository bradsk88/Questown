package ca.bradj.questown.town.quests.paths;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

class OnboardingPathValidatorTest {

    private static QuestPath parse(String json) {
        return QuestPathParser.parse(new Gson().fromJson(
                json, JsonObject.class
        ));
    }

    private static String oneBatch(String id, String quests) {
        return """
                {"id": "%s", "batches": [
                  {"id": "a", "quests": [%s]}]}""".formatted(id, quests);
    }

    static Stream<Arguments> files() {
        return Stream.of(
                Arguments.of(
                        "a beat posts one batch, so two are rejected",
                        """
                        {"id": "questown:miner", "batches": [
                          {"id": "a", "quests": [
                            {"job_change": "miner/coal"}]},
                          {"id": "b", "opens_after": ["a"],
                           "quests": [{"room": "questown:bakery"}]}]}""",
                        false
                ),
                Arguments.of(
                        "the miner beat's job finds it, so it needs one",
                        oneBatch(
                                OnboardingPaths.MINER_ID,
                                "{\"room\": \"questown:farm\"}"
                        ),
                        false
                ),
                Arguments.of(
                        "two job changes leave the miner's job in doubt",
                        oneBatch(
                                OnboardingPaths.MINER_ID,
                                "{\"job_change\": \"miner/coal\"},"
                                        + " {\"job_change\": \"crafter/stick\"}"
                        ),
                        false
                ),
                Arguments.of(
                        "a miner beat with one job change is kept",
                        oneBatch(
                                OnboardingPaths.MINER_ID,
                                "{\"job_change\": \"miner/coal\"}"
                        ),
                        true
                ),
                Arguments.of(
                        "only the miner needs a job change",
                        oneBatch(
                                "questown:rooms",
                                "{\"room\": \"questown:farm\"}"
                        ),
                        true
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("files")
    void errors_acceptOnlyOneBatch_andOneJobChangeForTheMiner(
            String reason,
            String json,
            boolean valid
    ) {
        Assertions.assertEquals(
                valid,
                OnboardingPathValidator.errors(parse(json)).isEmpty(),
                reason
        );
    }
}

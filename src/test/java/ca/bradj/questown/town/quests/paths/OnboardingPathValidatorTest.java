package ca.bradj.questown.town.quests.paths;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

class OnboardingPathValidatorTest {

    private static QuestPath withMinerQuests(String id, String quests) {
        return QuestPathParser.parse(new Gson().fromJson("""
                {"id": "%s", "batches": [
                  {"id": "gate", "quests": [{"room": "questown:farm"}]},
                  {"id": "miner", "opens_after": ["gate"],
                   "quests": [%s]}]}""".formatted(id, quests),
                JsonObject.class));
    }

    private static final String MINER_CHANGE =
            "{\"job_change\": \"miner/coal\"}";

    static Stream<Arguments> files() {
        return Stream.of(
                Arguments.of(
                        "the onboarding directory holds one path id",
                        withMinerQuests("questown:miner", MINER_CHANGE),
                        false
                ),
                Arguments.of(
                        "the miner batch's job finds the beat, so it needs one",
                        withMinerQuests(
                                OnboardingPaths.ID,
                                "{\"room\": \"questown:farm\"}"
                        ),
                        false
                ),
                Arguments.of(
                        "two job changes leave the miner's job in doubt",
                        withMinerQuests(OnboardingPaths.ID, MINER_CHANGE
                                + ", {\"job_change\": \"crafter/stick\"}"),
                        false
                ),
                Arguments.of(
                        "a miner batch with one job change is kept",
                        withMinerQuests(OnboardingPaths.ID, MINER_CHANGE),
                        true
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("files")
    void errors_acceptOnlyTheOnboardingId_andOneJobChangeForTheMiner(
            String reason,
            QuestPath path,
            boolean valid
    ) {
        Assertions.assertEquals(
                valid,
                OnboardingPathValidator.errors(path).isEmpty(),
                reason
        );
    }
}

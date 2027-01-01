package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

class OnboardingPathsTest {

    private static QuestPath onboarding(String id, String minerQuests) {
        return QuestPathParser.parse(new Gson().fromJson("""
                {"id": "%s", "batches": [
                  {"id": "gate", "quests": [{"room": "questown:farm"}]},
                  {"id": "miner", "opens_after": ["gate"],
                   "quests": [%s]}]}""".formatted(id, minerQuests),
                JsonObject.class));
    }

    private static final String ONE_JOB_CHANGE =
            "{\"job_change\": \"miner/coal\"}";

    @AfterEach
    void unload() {
        OnboardingPaths.index(ImmutableList.of());
    }

    static Stream<Arguments> loads() {
        QuestPath shipped = onboarding(OnboardingPaths.ID, ONE_JOB_CHANGE);
        QuestPath sameId = onboarding(
                OnboardingPaths.ID,
                ONE_JOB_CHANGE + ", {\"room\": \"questown:bakery\"}"
        );
        QuestPath otherId = onboarding("questown:miner", ONE_JOB_CHANGE);
        QuestPath noJobChange = onboarding(
                OnboardingPaths.ID, "{\"room\": \"questown:farm\"}"
        );
        QuestPath twoJobChanges = onboarding(
                OnboardingPaths.ID,
                ONE_JOB_CHANGE + ", {\"job_change\": \"crafter/stick\"}"
        );
        QuestPath noMinerBatch = QuestPathParser.parse(new Gson().fromJson(
                """
                {"id": "%s", "batches": [
                  {"id": "gate", "quests": [{"room": "questown:farm"}]}]}"""
                        .formatted(OnboardingPaths.ID),
                JsonObject.class
        ));
        return Stream.of(
                Arguments.of("the shipped file is kept",
                        List.of(shipped), Optional.of(shipped)),
                Arguments.of("a second file with the id is dropped and logged",
                        List.of(shipped, sameId), Optional.of(shipped)),
                Arguments.of("a file with another id, such as the old miner"
                                + " beat's, is dropped",
                        List.of(otherId), Optional.empty()),
                Arguments.of("a miner batch with no job change names no job",
                        List.of(noJobChange), Optional.empty()),
                Arguments.of("a miner batch with two job changes names two",
                        List.of(twoJobChanges), Optional.empty()),
                Arguments.of("a file with no miner batch names no miner job",
                        List.of(noMinerBatch), Optional.empty())
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("loads")
    void index_keepsTheFirstValidOnboardingFile(
            String why,
            List<QuestPath> files,
            Optional<QuestPath> expected
    ) {
        OnboardingPaths.index(ImmutableList.copyOf(files));

        Assertions.assertEquals(expected, OnboardingPaths.path(), why);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "an onboarding tag names its batch | questown:onboarding/gate"
                    + " | gate",
            "a curated path's tag is not onboarding"
                    + " | questown:outfitter/start |",
            "a bare batch id is no tag | gate |"
    })
    void batchIdIn_readsTheBatchOnlyFromAnOnboardingTag(
            String why,
            String tag,
            String expected
    ) {
        Assertions.assertEquals(
                Optional.ofNullable(expected),
                OnboardingPaths.batchIdIn(tag),
                why
        );
    }
}

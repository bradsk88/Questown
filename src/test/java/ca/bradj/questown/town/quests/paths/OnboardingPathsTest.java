package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Onboarding beats are looked up by id, one batch per file. */
class OnboardingPathsTest {

    private static QuestPath beat(String id, String room) {
        return QuestPathParser.parse(new Gson().fromJson("""
                {"id": "%s", "batches": [
                  {"id": "a", "quests": [{"room": "%s"}]}]}"""
                .formatted(id, room), JsonObject.class));
    }

    @AfterEach
    void unload() {
        OnboardingPaths.index(ImmutableList.of());
    }

    static Stream<Arguments> lookups() {
        QuestPath miner = beat("questown:miner", "questown:farm");
        QuestPath sameId = beat("questown:miner", "questown:bakery");
        return Stream.of(
                Arguments.of(
                        "a loaded beat is found by its id",
                        List.of(miner),
                        "questown:miner",
                        Optional.of(miner)
                ),
                Arguments.of(
                        "an id no file holds finds nothing, so its gate waits",
                        List.of(miner),
                        "questown:cook",
                        Optional.empty()
                ),
                Arguments.of(
                        "a second file with a kept id is dropped and logged",
                        List.of(miner, sameId),
                        "questown:miner",
                        Optional.of(miner)
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lookups")
    void get_returnsTheBeatTheIndexKept(
            String why,
            List<QuestPath> loaded,
            String id,
            Optional<QuestPath> expected
    ) {
        OnboardingPaths.index(ImmutableList.copyOf(loaded));

        Assertions.assertEquals(expected, OnboardingPaths.get(id), why);
    }

    @Test
    void index_dropsAFileWithTwoBatches_sinceABeatPostsOnlyOne() {
        QuestPath twoBatches = QuestPathParser.parse(new Gson().fromJson("""
                {"id": "questown:miner", "batches": [
                  {"id": "a", "quests": [{"room": "questown:farm"}]},
                  {"id": "b", "opens_after": ["a"],
                   "quests": [{"room": "questown:bakery"}]}]}""",
                JsonObject.class));

        OnboardingPaths.index(ImmutableList.of(twoBatches));

        Assertions.assertEquals(
                Optional.empty(),
                OnboardingPaths.get("questown:miner")
        );
    }
}

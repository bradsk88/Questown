package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Optional;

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

    @Test
    void get_findsALoadedBeatById() {
        QuestPath miner = beat("questown:miner", "questown:farm");

        OnboardingPaths.index(ImmutableList.of(miner));

        Assertions.assertEquals(
                Optional.of(miner),
                OnboardingPaths.get("questown:miner")
        );
    }

    @Test
    void get_isEmptyForAnIdNoFileHolds() {
        OnboardingPaths.index(ImmutableList.of(
                beat("questown:miner", "questown:farm")
        ));

        Assertions.assertEquals(
                Optional.empty(),
                OnboardingPaths.get("questown:cook")
        );
    }

    @Test
    void index_keepsTheFirstOfTwoBeatsWithOneId_andDropsTheSecond() {
        QuestPath first = beat("questown:miner", "questown:farm");
        QuestPath second = beat("questown:miner", "questown:bakery");

        OnboardingPaths.index(ImmutableList.of(first, second));

        Assertions.assertEquals(
                Optional.of(first),
                OnboardingPaths.get("questown:miner")
        );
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

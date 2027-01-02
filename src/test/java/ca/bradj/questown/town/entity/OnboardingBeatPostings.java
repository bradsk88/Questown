package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.quests.paths.QuestPathProgress;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.complete;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.completeBeat;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Each onboarding beat as the engine posts it, one batch at a time, in a
 * town walked through the whole onboarding.
 */
final class OnboardingBeatPostings {

    private OnboardingBeatPostings() {
    }

    static QuestPath onboarding() {
        return OnboardingFilesOnDisk.onboarding().orElseThrow();
    }

    private static TestTutorialTownView.Builder facts(
            TownQuests town,
            int villagers,
            int bedsShort
    ) {
        return TestTutorialTownView.builder()
                .villagerCount(villagers)
                .bedroomQuestsNeeded(bedsShort)
                .villagerRoots("cook")
                .questsDoneIn(town)
                .roomForJob(new ResourceLocation(
                        "block_room/block.questown.mineshaft"
                ));
    }

    /**
     * Each beat's posting by its batch id, walking one town from a new
     * flag to the miner beat with {@code bedsShort} beds short.
     */
    static Map<String, BeatPosting> walk(int bedsShort) {
        TownQuests town = TutorialPhaseFixtures.newTownQuests();
        Map<String, BeatPosting> postings = new LinkedHashMap<>();
        postDue(town, facts(town, 0, bedsShort), postings);
        complete(town, SpecialQuests.CAMPFIRE, SpecialQuests.TOWN_GATE);
        postDue(town, facts(town, 0, bedsShort), postings);
        complete(town, SpecialQuests.EMPTY_ROOM);
        postDue(town, facts(town, 0, bedsShort), postings);
        TutorialPhaseFixtures.completeBasicsFromFile(town);
        postDue(town, facts(town, 1, bedsShort), postings);
        completeBeat(town, OnboardingPaths.HUNTER_GATHERER_BATCH);
        postDue(town, facts(town, 1, bedsShort), postings);
        completeBeat(town, OnboardingPaths.BEDROOM_BATCH);
        postDue(town, facts(town, 2, bedsShort), postings);
        complete(town, JobID.toRL(OnboardingFilesOnDisk.onboardingCookJob()));
        postDue(town, facts(town, 2, bedsShort), postings);
        completeBeat(town, OnboardingPaths.COOK_FOLLOW_UP_BATCH);
        postDue(town, facts(town, 3, bedsShort), postings);
        return postings;
    }

    /**
     * Posts each batch the engine finds due, each with its own view, so
     * each posting's effects are its own.
     */
    private static void postDue(
            TownQuests town,
            TestTutorialTownView.Builder facts,
            Map<String, BeatPosting> postings
    ) {
        QuestPath path = onboarding();
        List<QuestPath.Batch> due = QuestPathProgress.toPost(
                path,
                town.pathBatchIds(path, false),
                town.pathBatchIds(path, true),
                facts.build()
        );
        for (QuestPath.Batch batch : due) {
            postings.put(batch.id(), postOne(town, facts.build(), path, batch));
        }
    }

    private static BeatPosting postOne(
            TownQuests town,
            TestTutorialTownView view,
            QuestPath path,
            QuestPath.Batch batch
    ) {
        Set<MCQuestBatch> before =
                new HashSet<>(town.questBatches.getAllBatches());
        town.postOnboardingBatch(view, path, batch);
        List<MCQuestBatch> posted = town.questBatches.getAllBatches()
                .stream()
                .filter(b -> !before.contains(b))
                .toList();
        assertEquals(1, posted.size(), batch.id() + ": one batch posts");
        return BeatPosting.of(posted.get(0), gameRewardAsked(view), view);
    }

    /**
     * The reward a beat asked its view for, as the game builds it: the
     * walked town's own rewards are no-ops, since completing a batch
     * applies its reward and these towns have no flag behind them.
     */
    private static MCReward gameRewardAsked(TestTutorialTownView asked) {
        TestTutorialTownView game = TestTutorialTownView.builder()
                .realRewards().build();
        if (!asked.getRewardPhaseNames().isEmpty()) {
            return game.makeReward(asked.getRewardPhaseNames().get(0));
        }
        return game.makeReward(asked.getBatchRewards().get(0));
    }
}

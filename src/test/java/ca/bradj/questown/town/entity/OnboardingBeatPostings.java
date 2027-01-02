package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Each onboarding beat posted both ways in one town: the onboarding.json
 * batch, built the way a path batch is, and the batch the Java builder
 * posts for that beat.
 */
final class OnboardingBeatPostings {

    private OnboardingBeatPostings() {
    }

    static QuestPath onboarding() {
        return OnboardingFilesOnDisk.onboarding().orElseThrow();
    }

    static TestTutorialTownView.Builder viewBuilder(
            int villagers,
            int bedsShort
    ) {
        return TestTutorialTownView.builder()
                .villagerCount(villagers)
                .bedroomQuestsNeeded(bedsShort)
                .villagerRoots("cook")
                .roomForJob(new ResourceLocation(
                        "block_room/block.questown.mineshaft"
                ));
    }

    static void completeAll(TownQuests town, ResourceLocation... wanted) {
        for (ResourceLocation id : wanted) {
            town.questBatches.markRecipeAsComplete(null, id);
        }
    }

    static Map<String, JavaAndFileBeat> dayOne() {
        TownQuests town = OnboardingFilesOnDisk.townQuests();
        TestTutorialTownView view = viewBuilder(0, 0).realRewards().build();
        Map<String, JavaAndFileBeat> beats = new LinkedHashMap<>();
        javaDayOneBeats().forEach((id, posting) -> beats.put(
                id, new JavaAndFileBeat(posting, fromFile(town, view, id))
        ));
        return beats;
    }

    private static Map<String, BeatPosting> javaDayOneBeats() {
        Map<String, BeatPosting> java = new LinkedHashMap<>();
        java.put(OnboardingPaths.CAMPFIRE_BATCH,
                javaDayOne(OnboardingBeatBatches.campfire(null)));
        java.put(OnboardingPaths.GATE_BATCH,
                javaDayOne(OnboardingBeatBatches.gate(null)));
        java.put(OnboardingPaths.EMPTY_ROOM_BATCH, javaDayOne(
                OnboardingBeatBatches.emptyRoom(null),
                OnboardingBeatBatches.EMPTY_ROOM_MESSAGE
        ));
        java.put(OnboardingPaths.BASICS_BATCH, javaDayOne(
                OnboardingBeatBatches.basics(
                        null, viewBuilder(0, 0).realRewards().build()
                ),
                OnboardingBeatBatches.NEW_QUESTS_NOTICE
        ));
        java.put(OnboardingPaths.FIRST_WORK_REQUEST_BATCH,
                javaDayOne(OnboardingBeatBatches.firstWorkRequest(null)));
        return java;
    }

    /**
     * Walks one town through the Java beats after the basics, taking the
     * file's batch for each just before the Java posts it.
     */
    static Map<String, JavaAndFileBeat> afterTheBasics(int bedsShort) {
        TownQuests town = TutorialPhaseFixtures.questsWithDayOneBatches();
        TutorialPhaseFixtures.completeBasics(town);
        Map<String, JavaAndFileBeat> beats = new LinkedHashMap<>();
        beats.put(OnboardingPaths.HUNTER_GATHERER_BATCH, javaAndFileBeat(
                town, viewBuilder(1, bedsShort),
                OnboardingPaths.HUNTER_GATHERER_BATCH,
                town::addTutorialBatches
        ));
        completeHunterGatherer(town);
        beats.put(OnboardingPaths.BEDROOM_BATCH, javaAndFileBeat(
                town, viewBuilder(1, bedsShort), OnboardingPaths.BEDROOM_BATCH,
                town::addTutorialBatches
        ));
        completeAll(town, SpecialQuests.BEDROOM);
        beats.put(OnboardingPaths.COOK_BATCH, javaAndFileBeat(
                town, viewBuilder(2, bedsShort), OnboardingPaths.COOK_BATCH,
                town::addTutorialBatches
        ));
        completeAll(town, JobID.toRL(TownQuests.ONBOARDING_COOK_JOB));
        beats.put(OnboardingPaths.COOK_FOLLOW_UP_BATCH, javaAndFileBeat(
                town, viewBuilder(2, bedsShort),
                OnboardingPaths.COOK_FOLLOW_UP_BATCH,
                town::postCookFollowUpIfDue
        ));
        beats.put(OnboardingPaths.MINER_BATCH, javaAndFileBeat(
                town, viewBuilder(3, bedsShort), OnboardingPaths.MINER_BATCH,
                town::addTutorialBatches
        ));
        return beats;
    }

    private static void completeHunterGatherer(TownQuests town) {
        completeAll(town,
                TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW.location(),
                Compat.getItemId(Items.STONE_SWORD),
                JobID.toRL(new JobID("hunter", "sword")),
                SpecialQuests.BEDROOM
        );
    }

    /**
     * The file's batch built now in {@code quests}' town, tagged, with the
     * effects a path batch's posting has: its on_post, then the new-quests
     * notice when due.
     */
    private static BeatPosting fromFile(
            TownQuests quests,
            TestTutorialTownView view,
            String batchId
    ) {
        QuestPath.Batch batch = onboarding().batch(batchId).orElseThrow();
        MCQuestBatch built = quests.pathQuestBatch(
                view, batch, PathBatches.reward(view, onboarding(), batch)
        );
        String tag = onboarding().batchTag(batch);
        built.getAll().forEach(q -> q.setPathBatch(tag));
        TestTutorialTownView effects = viewBuilder(0, 0).build();
        PathBatches.runOnPost(effects, batch.onPost());
        if (batch.onPost().noticeDue()) {
            effects.broadcastMessage(OnboardingBeatBatches.NEW_QUESTS_NOTICE);
        }
        return BeatPosting.of(built, effects);
    }

    /**
     * The reward a Java beat asked its view for, as the game builds it:
     * the chain's own rewards are no-ops, since completing a batch applies
     * its reward and these towns have no flag behind them.
     */
    private static MCReward gameRewardAsked(TestTutorialTownView asked) {
        TestTutorialTownView game = viewBuilder(0, 0).realRewards().build();
        if (!asked.getRewardPhaseNames().isEmpty()) {
            return game.makeReward(asked.getRewardPhaseNames().get(0));
        }
        return game.makeReward(asked.getBatchRewards().get(0));
    }

    /** A Java beat whose builder posts silently or with a fixed text. */
    private static BeatPosting javaDayOne(
            MCQuestBatch batch,
            String... said
    ) {
        TestTutorialTownView effects = viewBuilder(0, 0).build();
        for (String message : said) {
            effects.broadcastMessage(message);
        }
        return BeatPosting.of(batch, effects);
    }

    private static JavaAndFileBeat javaAndFileBeat(
            TownQuests town,
            TestTutorialTownView.Builder facts,
            String batchId,
            Consumer<TutorialTownView> poster
    ) {
        TestTutorialTownView view = facts.build();
        BeatPosting file = fromFile(
                town, facts.realRewards().build(), batchId
        );
        Set<MCQuestBatch> before =
                new HashSet<>(town.questBatches.getAllBatches());
        poster.accept(view);
        List<MCQuestBatch> posted = town.questBatches.getAllBatches()
                .stream()
                .filter(b -> !before.contains(b))
                .toList();
        assertEquals(1, posted.size(), batchId + ": one Java batch posts");
        return new JavaAndFileBeat(
                BeatPosting.of(posted.get(0), gameRewardAsked(view), view),
                file
        );
    }
}

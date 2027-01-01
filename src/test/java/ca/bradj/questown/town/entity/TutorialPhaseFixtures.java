package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCQuestBatches;
import ca.bradj.questown.town.quests.QuestBatch;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Towns whose onboarding has reached a given tutorial phase. */
final class TutorialPhaseFixtures {

    private static final QuestBatch.ChangeListener<MCQuest> NO_OP_LISTENER =
            new QuestBatch.ChangeListener<>() {
                @Override
                public void questCompleted(MCQuest quest) {}

                @Override
                public void questBatchCompleted(
                        QuestBatch<?, ?, ?, ?> quest
                ) {}

                @Override
                public void questLost(MCQuest quest) {}
            };

    private TutorialPhaseFixtures() {
    }

    /** The job the onboarding file's cook batch changes a villager to. */
    static final JobID COOK_JOB = new JobID("cook", "extract");

    static TownQuests newTownQuests() {
        return listenedTo(OnboardingFilesOnDisk.townQuests());
    }

    private static TownQuests listenedTo(TownQuests quests) {
        quests.questBatches.addChangeListener(NO_OP_LISTENER);
        return quests;
    }

    /**
     * The first day's beats are done (the campfire, the gate, the empty
     * room), each posted by the onboarding engine; the basics batch is
     * open.
     */
    static TownQuests questsWithDayOneBatches() {
        return questsWithDayOneBatches(OnboardingFilesOnDisk.townQuests());
    }

    private static TownQuests questsWithDayOneBatches(TownQuests blankTown) {
        TownQuests quests = listenedTo(blankTown);
        TestTutorialTownView noVillager = facts(quests, 0).build();
        quests.postOnboardingStarters(noVillager);
        complete(quests, SpecialQuests.CAMPFIRE, SpecialQuests.TOWN_GATE);
        quests.postOnboardingBatchesIfDue(noVillager);
        complete(quests, SpecialQuests.EMPTY_ROOM);
        quests.postOnboardingBatchesIfDue(noVillager);
        return quests;
    }

    /**
     * A view with {@code villagers} villagers whose {@code quests_done}
     * reads {@code quests}.
     */
    static TestTutorialTownView.Builder facts(
            TownQuests quests,
            int villagers
    ) {
        return TestTutorialTownView.builder()
                .villagerCount(villagers)
                .questsDoneIn(quests);
    }

    static void completeBasics(TownQuests quests) {
        complete(quests, SpecialQuests.JOB_BOARD, SpecialQuests.STORE_ROOM_SMALL);
    }

    static void complete(TownQuests quests, ResourceLocation... wanted) {
        for (ResourceLocation id : wanted) {
            quests.questBatches.markRecipeAsComplete(null, id);
        }
    }

    /** Completes every quest of the batch the engine posted for a beat. */
    static void completeBeat(TownQuests quests, String batchId) {
        String tag = OnboardingPaths.batchTag(batchId);
        for (MCQuestBatch batch : quests.questBatches.getAllBatches()) {
            for (MCQuest q : List.copyOf(batch.getAll())) {
                if (q.pathBatch().equals(Optional.of(tag))) {
                    batch.markRecipeAsComplete(null, q.getWantedId());
                }
            }
        }
    }

    /** The hunter-gatherer batch and the newcomer's bedroom are done. */
    static TownQuests questsAtPhase2_5() {
        return questsAtPhase2_5(OnboardingFilesOnDisk.townQuests());
    }

    private static TownQuests questsAtPhase2_5(TownQuests blankTown) {
        TownQuests quests = questsWithDayOneBatches(blankTown);
        completeBasics(quests);
        TestTutorialTownView twoVillagers = facts(quests, 2).build();
        quests.postOnboardingBatchesIfDue(twoVillagers);
        completeBeat(quests, OnboardingPaths.HUNTER_GATHERER_BATCH);
        quests.postOnboardingBatchesIfDue(twoVillagers);
        completeBeat(quests, OnboardingPaths.BEDROOM_BATCH);
        return quests;
    }

    /**
     * The cook and its follow-up are done with two villagers: the miner
     * beat waits for a third.
     */
    static TownQuests questsBeforeTheMinerBeat() {
        return questsBeforeTheMinerBeat(OnboardingFilesOnDisk.townQuests());
    }

    private static TownQuests questsBeforeTheMinerBeat(TownQuests blankTown) {
        TownQuests quests = questsAtPhase2_5(blankTown);
        TestTutorialTownView.Builder cookTown = facts(quests, 2)
                .villagerRoots("cook");
        quests.postOnboardingBatchesIfDue(cookTown.build());
        completeBeat(quests, OnboardingPaths.COOK_BATCH);
        quests.postOnboardingBatchesIfDue(cookTown.build());
        completeBeat(quests, OnboardingPaths.COOK_FOLLOW_UP_BATCH);
        return quests;
    }

    /**
     * The cook, its follow-up and the miner beat are done as well: the
     * town is at the fork.
     */
    static TownQuests questsWithTwoJobChangesDone() {
        return questsWithTwoJobChangesDone(OnboardingFilesOnDisk.townQuests());
    }

    private static TownQuests questsWithTwoJobChangesDone(
            TownQuests blankTown
    ) {
        TownQuests quests = questsBeforeTheMinerBeat(blankTown);
        quests.postOnboardingBatchesIfDue(
                facts(quests, 3).villagerRoots("cook").build()
        );
        completeMinerBeat(quests);
        return quests;
    }

    static void completeMinerBeat(TownQuests quests) {
        completeBeat(quests, OnboardingPaths.MINER_BATCH);
    }

    /** The crafter's stick and bowl batches are done as well. */
    static TownQuests questsWithCrafterDone() {
        TownQuests quests = questsWithTwoJobChangesDone();

        TestTutorialTownView view = TestTutorialTownView.builder()
                .villagerCount(3)
                .build();
        quests.addTutorialBatches(view);

        quests.questBatches.markRecipeAsComplete(
                null, JobID.toRL(new JobID("crafter", "stick")));
        quests.questBatches.markRecipeAsComplete(
                null, new ResourceLocation("questown", "crafting_room"));
        quests.questBatches.markRecipeAsComplete(
                null, JobID.toRL(new JobID("crafter", "bowl")));

        return quests;
    }

    /**
     * A town through the miner beat, as a save from before the tags: the
     * Java-era beats, untagged, with no empty-room, first-work-request or
     * cook follow-up beat, and the cook batch still open.
     */
    static TownQuests questsSavedBeforeTheTags() {
        return questsSavedBeforeTheTags(OnboardingFilesOnDisk::onboarding);
    }

    static TownQuests questsSavedBeforeTheTags(
            Supplier<Optional<QuestPath>> onboardingFile
    ) {
        TownQuests town = listenedTo(new TownQuests(onboardingFile));
        town.questBatches.add(savedBatch(false, done(SpecialQuests.CAMPFIRE)));
        town.questBatches.add(savedBatch(true, done(SpecialQuests.TOWN_GATE)));
        town.questBatches.add(savedBatch(true,
                done(SpecialQuests.JOB_BOARD),
                done(SpecialQuests.STORE_ROOM_SMALL)));
        town.questBatches.add(savedBatch(true,
                doneQuest(MCQuest.loot(null, null,
                        TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW.location(), 1)),
                doneQuest(MCQuest.item(null, null,
                        Compat.getItemId(Items.STONE_SWORD), 4)),
                doneQuest(MCQuest.jobChange(null, null,
                        new JobID("hunter", "sword")))));
        town.questBatches.add(savedBatch(true, done(SpecialQuests.BEDROOM)));
        town.questBatches.add(savedBatch(true,
                doneQuest(MCQuest.jobChange(null, null,
                        COOK_JOB)),
                MCQuest.standalone(null, null,
                        new ResourceLocation("questown", "kitchen_small"))));
        town.questBatches.add(savedBatch(true,
                doneQuest(MCQuest.jobChange(null, null,
                        new JobID("miner", "coal"))),
                doneQuest(MCQuest.item(null, null,
                        Compat.getItemId(Items.WOODEN_PICKAXE), 4))));
        return town;
    }

    private static MCQuest done(ResourceLocation room) {
        return doneQuest(MCQuest.standalone(null, null, room));
    }

    private static MCQuest doneQuest(MCQuest quest) {
        return quest.completed(null);
    }

    private static MCQuestBatch savedBatch(
            boolean onboarding,
            MCQuest... quests
    ) {
        UUID batchUUID = UUID.randomUUID();
        MCQuestBatch.Inputs inputs = new MCQuestBatch.Inputs(batchUUID, null);
        for (MCQuest q : quests) {
            q.setOnboarding(onboarding);
            inputs.addNewQuest(q);
        }
        return inputs.withRewardUponCompletion(new NoOpReward());
    }

    static MCQuestBatch batchOf(MCQuest quest) {
        MCQuestBatch.Inputs inputs =
                new MCQuestBatch.Inputs(quest.getBatchUUID(), null);
        inputs.addNewQuest(quest);
        return inputs.withRewardUponCompletion(new NoOpReward());
    }
}

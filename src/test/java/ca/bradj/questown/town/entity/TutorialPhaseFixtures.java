package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCQuestBatches;
import ca.bradj.questown.town.quests.QuestBatch;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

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

    static TownQuests newTownQuests() {
        return listenedTo(OnboardingFilesOnDisk.townQuests());
    }

    static TownQuests listenedTo(TownQuests quests) {
        quests.questBatches.addChangeListener(NO_OP_LISTENER);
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

    static void complete(TownQuests quests, ResourceLocation... wanted) {
        for (ResourceLocation id : wanted) {
            quests.questBatches.markRecipeAsComplete(null, id);
        }
    }

    /** The campfire and town gate batches are done. */
    static TownQuests questsWithDayOneBatches() {
        TownQuests quests = newTownQuests();
        MCQuestBatch camp = new MCQuestBatch(null, null, new NoOpReward());
        camp.addNewQuest(null, SpecialQuests.CAMPFIRE);
        camp.markRecipeAsComplete(null, SpecialQuests.CAMPFIRE);
        quests.questBatches.add(camp);
        MCQuestBatch gate = new MCQuestBatch(null, null, new NoOpReward());
        gate.addNewQuest(null, SpecialQuests.TOWN_GATE);
        gate.markRecipeAsComplete(null, SpecialQuests.TOWN_GATE);
        quests.questBatches.add(gate);
        return quests;
    }

    static void completeBasics(TownQuests quests) {
        MCQuestBatch basics = new MCQuestBatch(null, null, new NoOpReward());
        basics.addNewQuest(null, SpecialQuests.JOB_BOARD);
        basics.addNewQuest(null, SpecialQuests.STORE_ROOM_SMALL);
        basics.markRecipeAsComplete(null, SpecialQuests.JOB_BOARD);
        basics.markRecipeAsComplete(null, SpecialQuests.STORE_ROOM_SMALL);
        quests.questBatches.add(basics);
    }

    /** The hunter-gatherer batch and the newcomer's bedroom are done. */
    static TownQuests questsAtPhase2_5() {
        TownQuests quests = questsWithDayOneBatches();
        completeBasics(quests);

        TestTutorialTownView view = TestTutorialTownView.builder()
                .villagerCount(2)
                .build();
        quests.addTutorialBatches(view);

        MCQuestBatches batches = quests.questBatches;
        batches.markRecipeAsComplete(
                null, JobID.toRL(new JobID("hunter", "sword")));
        batches.markRecipeAsComplete(
                null,
                TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW.location());
        batches.markRecipeAsComplete(
                null, Compat.getItemId(Items.STONE_SWORD));
        batches.markRecipeAsComplete(null, SpecialQuests.BEDROOM);

        quests.addTutorialBatches(view);
        batches.markRecipeAsComplete(null, SpecialQuests.BEDROOM);

        return quests;
    }

    /** The cook and miner job changes are done as well. */
    static TownQuests questsWithTwoJobChangesDone() {
        TownQuests quests = questsAtPhase2_5();

        TestTutorialTownView view = TestTutorialTownView.builder()
                .villagerCount(3)
                .build();
        quests.addTutorialBatches(view);

        quests.questBatches.markRecipeAsComplete(
                null, JobID.toRL(TownQuests.ONBOARDING_COOK_JOB));
        quests.questBatches.markRecipeAsComplete(
                null, TagsInit.Items.VILLAGER_COOKED_FOOD.location());

        quests.addTutorialBatches(view);
        completeMinerBeat(quests);

        return quests;
    }

    static void completeMinerBeat(TownQuests quests) {
        quests.questBatches.markRecipeAsComplete(
                null, JobID.toRL(new JobID("miner", "coal")));
        quests.questBatches.markRecipeAsComplete(
                null, new ResourceLocation("questown", "farm"));
        quests.questBatches.markRecipeAsComplete(
                null, Compat.getItemId(Items.WOODEN_PICKAXE));
        quests.questBatches.markRecipeAsComplete(
                null, Compat.getItemId(Items.COAL));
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
}

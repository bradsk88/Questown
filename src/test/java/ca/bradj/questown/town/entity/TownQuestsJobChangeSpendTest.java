package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.QuestBatch;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The job-change quest completes at the spend, if its job matches the decided one and it isn't another villager's. */
class TownQuestsJobChangeSpendTest {

    private static MCQuestBatch jobChangeBatch(
            JobID wantedJob,
            VillagerUUID owner
    ) {
        UUID batchUUID = UUID.randomUUID();
        MCQuest q = MCQuest.jobChange(batchUUID, owner, wantedJob);
        MCQuestBatch.Inputs inputs = new MCQuestBatch.Inputs(batchUUID, owner);
        inputs.addNewQuest(q);
        return inputs.withRewardUponCompletion(new NoOpReward());
    }

    private static MCQuestBatch onboardingJobChangeBatch(
            JobID wantedJob,
            VillagerUUID owner
    ) {
        UUID batchUUID = UUID.randomUUID();
        MCQuest q = MCQuest.jobChange(batchUUID, owner, wantedJob);
        q.setOnboarding(true);
        MCQuestBatch.Inputs inputs = new MCQuestBatch.Inputs(batchUUID, owner);
        inputs.addNewQuest(q);
        return inputs.withRewardUponCompletion(new NoOpReward());
    }

    private static TownQuests withBatch(MCQuestBatch batch) {
        TownQuests quests = new TownQuests();
        quests.questBatches.add(batch);
        // Swap the listener for a no-op, so no flag is needed.
        batch.addChangeListener(new QuestBatch.ChangeListener<MCQuest>() {
            @Override
            public void questCompleted(MCQuest quest) {
            }

            @Override
            public void questBatchCompleted(QuestBatch<?, ?, ?, ?> quest) {
            }

            @Override
            public void questLost(MCQuest quest) {
            }
        });
        return quests;
    }

    private static TownQuests withBatches(MCQuestBatch... batches) {
        TownQuests quests = new TownQuests();
        for (MCQuestBatch batch : batches) {
            quests.questBatches.add(batch);
            batch.addChangeListener(new QuestBatch.ChangeListener<MCQuest>() {
                @Override
                public void questCompleted(MCQuest quest) {
                }

                @Override
                public void questBatchCompleted(QuestBatch<?, ?, ?, ?> quest) {
                }

                @Override
                public void questLost(MCQuest quest) {
                }
            });
        }
        return quests;
    }

    @Test
    void spend_completesUnownedQuestForTheMatchingRoot() {
        TownQuests quests = withBatch(jobChangeBatch(new JobID("hunter", "hunter"), null));
        VillagerUUID villager = VillagerUUID.random();

        boolean completed = quests.markJobChangeCompleteAtSpend(villager, new JobID("hunter", "hunter"));

        assertTrue(completed, "the matching open quest completes at spend time");
        MCQuestBatch batch = quests.questBatches.getAllBatches().get(0);
        assertTrue(batch.getAll().get(0).isComplete());
        assertEquals(villager, batch.getOwner(), "the spending townie owns the quest");
    }

    @Test
    void spend_doesNotCompleteQuestOwnedByAnotherTownie() {
        VillagerUUID other = VillagerUUID.random();
        TownQuests quests = withBatch(jobChangeBatch(new JobID("hunter", "hunter"), other));
        VillagerUUID villager = VillagerUUID.random();

        boolean completed =
                quests.markJobChangeCompleteAtSpend(villager, new JobID("hunter", "hunter"));

        assertFalse(completed,
                "one BOP is one townie's change: a quest owned by another townie does not complete");
        assertFalse(quests.questBatches.getAllBatches().get(0).getAll().get(0).isComplete());
    }

    @Test
    void spend_doesNotCompleteQuestForADifferentRoot() {
        TownQuests quests = withBatch(jobChangeBatch(new JobID("cook", "cook"), null));
        VillagerUUID villager = VillagerUUID.random();

        boolean completed = quests.markJobChangeCompleteAtSpend(villager, new JobID("hunter", "hunter"));

        assertFalse(completed, "a pre-roll that did not land on the wanted root completes nothing");
    }

    @Test
    void spend_rootMatch_completesQuestWantedByASubJob() {
        // The quest names cook/mutton; the decided root is cook.
        TownQuests quests = withBatch(jobChangeBatch(new JobID("cook", "mutton"), null));
        VillagerUUID villager = VillagerUUID.random();

        boolean completed = quests.markJobChangeCompleteAtSpend(villager, new JobID("cook", "cook"));

        assertTrue(completed, "a family-root spend completes a sub-job-wanted quest");
    }

    @Test
    void spend_completedQuest_isNotCompletedAgain() {
        TownQuests quests = withBatch(jobChangeBatch(new JobID("hunter", "hunter"), null));
        VillagerUUID villager = VillagerUUID.random();

        quests.markJobChangeCompleteAtSpend(villager, new JobID("hunter", "hunter"));
        boolean second = quests.markJobChangeCompleteAtSpend(villager, new JobID("hunter", "hunter"));

        assertFalse(second, "an already-complete quest does not complete twice");
    }

    @Test
    void onboarding_openQuest_isOpenForAnyVillager() {
        TownQuests quests = withBatches(onboardingJobChangeBatch(new JobID("cook", "cook"), null));
        VillagerUUID villager = VillagerUUID.random();

        assertEquals(
                List.of(new JobID("cook", "cook")),
                quests.openOnboardingJobChanges(villager),
                "an unowned open onboarding quest is open to any villager"
        );
    }

    @Test
    void onboarding_ownedQuest_isOpenOnlyForTheOwner() {
        VillagerUUID owner = VillagerUUID.random();
        VillagerUUID other = VillagerUUID.random();
        TownQuests quests = withBatches(onboardingJobChangeBatch(new JobID("cook", "cook"), owner));

        assertEquals(
                List.of(new JobID("cook", "cook")),
                quests.openOnboardingJobChanges(owner)
        );
        assertTrue(quests.openOnboardingJobChanges(other).isEmpty(),
                "a quest owned by another villager is not this villager's");
    }

    @Test
    void onboarding_completedQuest_isNoLongerOpen() {
        VillagerUUID villager = VillagerUUID.random();
        MCQuestBatch batch = onboardingJobChangeBatch(new JobID("hunter", "hunter"), null);
        TownQuests quests = withBatches(batch);

        batch.markRecipeAsComplete(null, batch.getAll().get(0).getWantedId());

        assertTrue(quests.openOnboardingJobChanges(villager).isEmpty());
    }

    @Test
    void onboarding_nonOnboardingQuest_isNotListed() {
        VillagerUUID villager = VillagerUUID.random();
        TownQuests quests = withBatches(jobChangeBatch(new JobID("cook", "cook"), null));

        assertTrue(quests.openOnboardingJobChanges(villager).isEmpty());
    }

    @Test
    void onboarding_openQuests_areListedOldestFirst() {
        VillagerUUID villager = VillagerUUID.random();
        TownQuests quests = withBatches(
                onboardingJobChangeBatch(new JobID("hunter", "hunter"), null),
                onboardingJobChangeBatch(new JobID("cook", "cook"), null)
        );

        assertEquals(
                List.of(
                        new JobID("hunter", "hunter"),
                        new JobID("cook", "cook")
                ),
                quests.openOnboardingJobChanges(villager)
        );
    }

    @Test
    void onboarding_pickedJob_completesTheQuestAtSpend() {
        VillagerUUID villager = VillagerUUID.random();
        TownQuests quests = withBatches(onboardingJobChangeBatch(new JobID("cook", "cook"), null));

        boolean completed = quests.markJobChangeCompleteAtSpend(
                villager, quests.openOnboardingJobChanges(villager).get(0));

        assertTrue(completed);
        assertEquals(villager, quests.questBatches.getAllBatches().get(0).getOwner());
    }

    @Test
    void wantedRoots_includeCompleteAndOpenJobChangeQuests() {
        MCQuestBatch done = jobChangeBatch(new JobID("miner", "coal"), null);
        TownQuests quests = withBatches(
                done,
                onboardingJobChangeBatch(new JobID("baker", "bread"), null)
        );

        done.markRecipeAsComplete(null, done.getAll().get(0).getWantedId());

        assertEquals(Set.of("miner", "baker"), quests.jobChangeWantedRoots(),
                "a done job-change quest still counts as discovered");
    }
}

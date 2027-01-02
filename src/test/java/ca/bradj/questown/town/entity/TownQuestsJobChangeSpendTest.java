package ca.bradj.questown.town.entity;

import ca.bradj.questown.RootsCsv;
import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.SchoolRooms;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.QuestBatch;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
        // Inputs drives the batch through its normal construction path (quest + reward).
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

    private static final VillagerUUID ASKER = VillagerUUID.random();

    /**
     * A batch from a {@code kind:root/job:owner:state} cell: kind is
     * onboarding, plain or room; owner is asker, other or none; state is
     * open or done.
     */
    private static MCQuestBatch batch(String spec) {
        String[] parts = spec.split(":");
        VillagerUUID owner = switch (parts[2]) {
            case "asker" -> ASKER;
            case "other" -> VillagerUUID.random();
            default -> null;
        };
        MCQuestBatch batch = switch (parts[0]) {
            case "onboarding" -> onboardingJobChangeBatch(
                    RootsCsv.job(parts[1]).orElseThrow(), owner
            );
            case "plain" -> jobChangeBatch(
                    RootsCsv.job(parts[1]).orElseThrow(), owner
            );
            default -> roomBatch();
        };
        if (parts[3].equals("done")) {
            ResourceLocation wanted = batch.getAll().get(0).getWantedId();
            batch.markRecipeAsComplete(null, wanted);
        }
        return batch;
    }

    private static MCQuestBatch roomBatch() {
        UUID batchUUID = UUID.randomUUID();
        MCQuestBatch.Inputs inputs = new MCQuestBatch.Inputs(batchUUID, null);
        inputs.addNewQuest(MCQuest.standalone(
                batchUUID, null, SchoolRooms.SCHOOL
        ));
        return inputs.withRewardUponCompletion(new NoOpReward());
    }

    private static TownQuests withSpecs(String specs) {
        return withBatches(RootsCsv.roots(specs).stream()
                .map(TownQuestsJobChangeSpendTest::batch)
                .toArray(MCQuestBatch[]::new));
    }

    @ParameterizedTest(name = "{0}: {2}")
    @CsvSource({
            "onboarding:cook/cook:none:open, cook/cook, "
                    + "an unowned quest is open to any villager",
            "onboarding:cook/cook:asker:open, cook/cook, its owner's quest",
            "onboarding:cook/cook:other:open, '', another villager's quest",
            "onboarding:hunter/hunter:none:done, '', "
                    + "a done quest no longer starts a pick now",
            "plain:cook/cook:none:open, '', "
                    + "only onboarding changes start now",
            "onboarding:hunter/hunter:none:open "
                    + "onboarding:cook/cook:none:open, "
                    + "hunter/hunter cook/cook, oldest first",
            "room:x:none:open, '', not a job change",
    })
    void openOnboardingJobChanges_areTheAskersStartNowJobs(
            String specs,
            String expected,
            String reason
    ) {
        TownQuests quests = withSpecs(specs);

        assertEquals(
                RootsCsv.jobs(expected),
                quests.openOnboardingJobChanges(ASKER),
                reason
        );
    }

    @ParameterizedTest(name = "{0}: {2}")
    @CsvSource({
            "plain:miner/coal:none:done onboarding:baker/bread:none:open, "
                    + "miner baker, done and open quests both count",
            "plain:miner/coal:none:open plain:miner/stone:none:open, "
                    + "miner, a root wanted twice counts once",
            "room:x:none:open, '', not a job change",
            "'', '', no quests",
    })
    void jobChangeWantedRoots_areEveryJobChangeQuestsRoot(
            String specs,
            String expected,
            String reason
    ) {
        TownQuests quests = withSpecs(specs);

        assertEquals(
                Set.copyOf(RootsCsv.roots(expected)),
                quests.jobChangeWantedRoots(),
                reason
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
}

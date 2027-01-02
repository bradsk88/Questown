package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@link TownQuests#wantsJobChangeFrom(JobID)}: the change-job tab's red dot. */
class TownQuestsJobChangeAttentionTest {

    private static final JobID GATHERER = new JobID("gatherer", "gather");
    private static final JobID HUNTER = new JobID("hunter", "sword");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void openJobChangeQuestAndGatherer_wantsAttention() {
        assertTrue(townWith(MCQuest.jobChange(UUID.randomUUID(), null, HUNTER)).wantsJobChangeFrom(GATHERER));
    }

    @Test
    void noJobChangeQuest_noAttention() {
        assertFalse(new TownQuests().wantsJobChangeFrom(GATHERER));
    }

    @Test
    void completedJobChangeQuest_noAttention() {
        MCQuest done = MCQuest.jobChange(UUID.randomUUID(), null, HUNTER).completed(null);
        assertFalse(townWith(done).wantsJobChangeFrom(GATHERER));
    }

    @Test
    void villagerAlreadyHasAJob_noAttention() {
        assertFalse(townWith(MCQuest.jobChange(UUID.randomUUID(), null, HUNTER)).wantsJobChangeFrom(HUNTER));
    }

    @Test
    void onboardingBeforeTheFork_hidesJobChangeFromNonGatherers() {
        TownQuests quests = onboardingTown(false);
        assertTrue(quests.hidesJobChangeFrom(HUNTER));
        assertFalse(quests.hidesJobChangeFrom(GATHERER));
    }

    @Test
    void atTheFork_showsJobChangeToEveryone() {
        assertFalse(onboardingTown(true).hidesJobChangeFrom(HUNTER));
    }

    @Test
    void noOnboarding_showsJobChangeToEveryone() {
        assertFalse(townWith(MCQuest.jobChange(UUID.randomUUID(), null, HUNTER)).hidesJobChangeFrom(HUNTER));
    }

    private static TownQuests onboardingTown(boolean minerDone) {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();
        UUID batchUUID = UUID.randomUUID();
        MCQuestBatch.Inputs inputs = new MCQuestBatch.Inputs(batchUUID, null);
        MCQuest miner = MCQuest.jobChange(
                batchUUID, null, OnboardingFilesOnDisk.onboardingMinerJob()
        );
        if (minerDone) {
            miner = miner.completed(null);
        }
        miner.setOnboarding(true);
        miner.setPathBatch(
                OnboardingPaths.batchTag(OnboardingPaths.MINER_BATCH)
        );
        inputs.addNewQuest(miner);
        quests.addBatch(inputs.withRewardUponCompletion(new NoOpReward()));
        return quests;
    }

    private static TownQuests townWith(MCQuest q) {
        TownQuests quests = new TownQuests();
        MCQuestBatch.Inputs inputs = new MCQuestBatch.Inputs(UUID.randomUUID(), null);
        inputs.addNewQuest(q);
        quests.addBatch(inputs.withRewardUponCompletion(new NoOpReward()));
        return quests;
    }
}

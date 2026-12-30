package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.quests.paths.QuestPathParser;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The fork and the miner beat's posted check find the beat by the job
 * its onboarding file's job change names.
 */
class TownQuestsMinerJobFromFileTest {

    private static final JobID MINER = new JobID("miner", "coal");
    private static final JobID CRAFTER = new JobID("crafter", "stick");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theShippedMinerFile_asksForTheMinerJob() {
        assertEquals(MINER, OnboardingFilesOnDisk.minerJob());
    }

    @Test
    void withTheShippedFile_theForkOpensOnceTheMinerBatchIsDone() {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();
        addOnboardingJobChange(quests, MINER, false);
        assertFalse(quests.atTheFork());

        TownQuests done = OnboardingFilesOnDisk.townQuests();
        addOnboardingJobChange(done, MINER, true);
        assertTrue(done.atTheFork());
    }

    @Test
    void withAFileNamingAnotherJob_theForkWaitsOnThatJobsBatch() {
        TownQuests minerDone = townWithMinerBeatAsking(CRAFTER);
        addOnboardingJobChange(minerDone, MINER, true);
        assertFalse(minerDone.atTheFork());

        TownQuests crafterDone = townWithMinerBeatAsking(CRAFTER);
        addOnboardingJobChange(crafterDone, CRAFTER, true);
        assertTrue(crafterDone.atTheFork());
    }

    @Test
    void withNoMinerFileLoaded_theForkStaysClosed() {
        TownQuests quests = new TownQuests(id -> Optional.empty());
        addOnboardingJobChange(quests, MINER, true);

        assertFalse(quests.atTheFork());
    }

    @Test
    void withTheShippedFile_theBeatCountsAsPostedOnceItsJobChangeIs() {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();
        assertFalse(quests.minerBeatPosted());

        addOnboardingJobChange(quests, MINER, false);
        assertTrue(quests.minerBeatPosted());
    }

    @Test
    void withAFileNamingAnotherJob_onlyThatJobsChangeCountsAsPosted() {
        TownQuests minerPosted = townWithMinerBeatAsking(CRAFTER);
        addOnboardingJobChange(minerPosted, MINER, false);
        assertFalse(minerPosted.minerBeatPosted());

        TownQuests crafterPosted = townWithMinerBeatAsking(CRAFTER);
        addOnboardingJobChange(crafterPosted, CRAFTER, false);
        assertTrue(crafterPosted.minerBeatPosted());
    }

    @Test
    void withNoMinerFileLoaded_theBeatNeverCountsAsPosted() {
        TownQuests quests = new TownQuests(id -> Optional.empty());
        addOnboardingJobChange(quests, MINER, false);

        assertFalse(quests.minerBeatPosted());
    }

    private static TownQuests townWithMinerBeatAsking(JobID job) {
        QuestPath beat = QuestPathParser.parse(new Gson().fromJson("""
                {"id": "%s", "batches": [{"id": "miner", "quests": [
                  {"job_change": "%s/%s"}]}]}"""
                .formatted(OnboardingPaths.MINER_ID, job.rootId(), job.jobId()),
                JsonObject.class));
        return new TownQuests(id -> Optional.of(beat)
                .filter(b -> b.id().equals(id)));
    }

    private static void addOnboardingJobChange(
            TownQuests quests,
            JobID job,
            boolean complete
    ) {
        UUID batchUUID = UUID.randomUUID();
        MCQuestBatch.Inputs inputs = new MCQuestBatch.Inputs(batchUUID, null);
        MCQuest change = MCQuest.jobChange(batchUUID, null, job);
        if (complete) {
            change = change.completed(null);
        }
        change.setOnboarding(true);
        inputs.addNewQuest(change);
        quests.addBatch(inputs.withRewardUponCompletion(new NoOpReward()));
    }
}

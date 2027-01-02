package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCQuestBatches;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.quests.paths.QuestPathParser;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OnboardingMinerBeatTest {

    private static final JobID MINER_COAL = new JobID("miner", "coal");
    private static final JobID CRAFTER_STICK = new JobID("crafter", "stick");

    enum MinerFile {
        SHIPPED,
        ASKS_FOR_CRAFTER,
        NOT_LOADED
    }

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @ParameterizedTest(name = "{2}")
    @CsvSource({
            "SHIPPED, miner, the shipped file asks for the job saves hold",
            "ASKS_FOR_CRAFTER, crafter, the file's one job change names it",
            "NOT_LOADED, , no file loaded names no job",
    })
    void job_isTheOneTheFilesJobChangeNames(
            MinerFile file,
            String expectedRoot,
            String reason
    ) {
        Optional<ResourceLocation> expected = Optional.ofNullable(expectedRoot)
                .map(root -> JobID.toRL(jobNamed(root)));

        assertEquals(
                expected,
                new OnboardingMinerBeat(loader(file)).job(),
                reason
        );
    }

    @Test
    void theMinerFile_isAnArrivalBatch_soTheNewVillagerIsProvisionedFor() {
        OnboardingMinerBeat beat = new OnboardingMinerBeat(
                loader(MinerFile.SHIPPED)
        );

        assertTrue(beat.batch().orElseThrow().arrival());
    }

    @ParameterizedTest(name = "{4}")
    @CsvSource({
            "SHIPPED, miner, false, false, the miner batch is still open",
            "SHIPPED, miner, true, true, the miner batch is done",
            "ASKS_FOR_CRAFTER, miner, true, false, the file asks for crafter",
            "ASKS_FOR_CRAFTER, crafter, true, true, the named job is done",
            "NOT_LOADED, miner, true, false, no job identifies the beat",
    })
    void isComplete_onlyOnceTheBatchForTheFilesJobIsDone(
            MinerFile file,
            String jobAdded,
            boolean jobChangeDone,
            boolean expected,
            String reason
    ) {
        MCQuestBatches batches = new MCQuestBatches(MCQuestBatch::new);
        addOnboardingJobChange(batches, jobNamed(jobAdded), jobChangeDone);

        OnboardingMinerBeat beat = new OnboardingMinerBeat(loader(file));

        assertEquals(expected, beat.isComplete(batches), reason);
    }

    @ParameterizedTest(name = "{3}")
    @CsvSource({
            "SHIPPED, , false, no job change is posted yet",
            "SHIPPED, miner, true, the named job change is posted",
            "ASKS_FOR_CRAFTER, miner, false, the file asks for crafter",
            "ASKS_FOR_CRAFTER, crafter, true, the named job change is posted",
            "NOT_LOADED, miner, false, no job identifies the beat",
    })
    void isPosted_onlyOnceAJobChangeForTheFilesJobIs(
            MinerFile file,
            String jobAdded,
            boolean expected,
            String reason
    ) {
        MCQuestBatches batches = new MCQuestBatches(MCQuestBatch::new);
        if (jobAdded != null) {
            addOnboardingJobChange(batches, jobNamed(jobAdded), false);
        }

        OnboardingMinerBeat beat = new OnboardingMinerBeat(loader(file));

        assertEquals(expected, beat.isPosted(batches), reason);
    }

    private static JobID jobNamed(String root) {
        return root.equals("miner") ? MINER_COAL : CRAFTER_STICK;
    }

    private static Supplier<Optional<QuestPath>> loader(MinerFile file) {
        return switch (file) {
            case SHIPPED -> OnboardingFilesOnDisk::onboarding;
            case ASKS_FOR_CRAFTER -> minerBeatAsking(CRAFTER_STICK);
            case NOT_LOADED -> Optional::empty;
        };
    }

    private static Supplier<Optional<QuestPath>> minerBeatAsking(JobID job) {
        QuestPath onboarding = QuestPathParser.parse(new Gson().fromJson("""
                {"id": "%s", "batches": [{"id": "%s", "quests": [
                  {"job_change": "%s/%s"}]}]}"""
                .formatted(
                        OnboardingPaths.ID, OnboardingPaths.MINER_BATCH,
                        job.rootId(), job.jobId()
                ),
                JsonObject.class));
        return () -> Optional.of(onboarding);
    }

    private static void addOnboardingJobChange(
            MCQuestBatches batches,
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
        batches.add(inputs.withRewardUponCompletion(new NoOpReward()));
    }
}

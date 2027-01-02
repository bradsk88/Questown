package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatches;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * The onboarding miner beat, read from the onboarding file's miner batch
 * and found among a town's quest batches by the job its one job change
 * names. With no loaded onboarding file, the beat is never posted and
 * never complete.
 */
final class OnboardingMinerBeat {

    private final Supplier<Optional<QuestPath>> onboardingPath;

    OnboardingMinerBeat(Supplier<Optional<QuestPath>> onboardingPath) {
        this.onboardingPath = onboardingPath;
    }

    /** Empty when the onboarding file did not load. */
    Optional<QuestPath.Batch> batch() {
        return onboardingPath.get()
                .flatMap(p -> p.batch(OnboardingPaths.MINER_BATCH));
    }

    /** Empty when the onboarding file did not load. */
    Optional<ResourceLocation> job() {
        return batch()
                .flatMap(PathBatches::jobOfOnlyJobChange)
                .map(JobID::toRL);
    }

    boolean isPosted(MCQuestBatches questBatches) {
        return job()
                .map(job -> questBatches.includes(q -> asksForJob(q, job)))
                .orElse(false);
    }

    boolean isComplete(MCQuestBatches questBatches) {
        return job()
                .map(job -> onboardingBatchIsComplete(questBatches, job))
                .orElse(false);
    }

    private static boolean onboardingBatchIsComplete(
            MCQuestBatches questBatches,
            ResourceLocation job
    ) {
        return questBatches.getAllBatches().stream()
                .filter(b -> b.getAll().stream().anyMatch(
                        q -> q.isOnboarding() && asksForJob(q, job)
                ))
                .anyMatch(b -> b.getAll().stream().allMatch(Quest::isComplete));
    }

    private static boolean asksForJob(MCQuest quest, ResourceLocation job) {
        return quest.getType() == Quest.QuestType.JOB_CHANGE
                && job.equals(quest.getWantedId());
    }
}

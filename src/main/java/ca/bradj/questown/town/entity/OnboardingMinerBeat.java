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
 * Finds the onboarding miner beat among a town's quest batches by the job
 * the onboarding file's miner batch changes a villager to. With no loaded
 * onboarding file, the beat is never posted and never complete.
 */
final class OnboardingMinerBeat {

    private final Supplier<Optional<QuestPath>> onboardingPath;
    private final MCQuestBatches questBatches;

    OnboardingMinerBeat(
            Supplier<Optional<QuestPath>> onboardingPath,
            MCQuestBatches questBatches
    ) {
        this.onboardingPath = onboardingPath;
        this.questBatches = questBatches;
    }

    /** Empty when the onboarding file did not load. */
    Optional<ResourceLocation> job() {
        return onboardingPath.get()
                .flatMap(p -> p.batch(OnboardingPaths.MINER_BATCH))
                .flatMap(PathBatches::onlyJobChangedTo)
                .map(JobID::toRL);
    }

    boolean isPosted() {
        return job()
                .map(job -> questBatches.includes(q -> asksForJob(q, job)))
                .orElse(false);
    }

    boolean isComplete() {
        return job().map(this::onboardingBatchForJobIsComplete)
                .orElse(false);
    }

    private boolean onboardingBatchForJobIsComplete(ResourceLocation job) {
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

package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatches;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.function.Function;

/**
 * Finds the onboarding miner beat among a town's quest batches by the job
 * its onboarding file's one job change names. With no loaded miner file,
 * the beat is never posted and never complete.
 */
final class OnboardingMinerBeat {

    private final Function<String, Optional<QuestPath>> onboardingPaths;
    private final MCQuestBatches questBatches;

    OnboardingMinerBeat(
            Function<String, Optional<QuestPath>> onboardingPaths,
            MCQuestBatches questBatches
    ) {
        this.onboardingPaths = onboardingPaths;
        this.questBatches = questBatches;
    }

    /** Empty when the miner file did not load. */
    Optional<ResourceLocation> job() {
        return onboardingPaths.apply(OnboardingPaths.MINER_ID)
                .map(beat -> beat.batches().get(0))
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

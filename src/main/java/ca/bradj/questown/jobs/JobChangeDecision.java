package ca.bradj.questown.jobs;

import com.google.common.collect.ImmutableList;

import java.util.List;
import java.util.Optional;

/**
 * What a Block of Progress spend on a job change schedules.
 *
 * @param job       the job the villager takes; empty for a random roll
 * @param startsNow true when the change applies at the spend instead of the
 *                  next morning
 */
public record JobChangeDecision(Optional<JobID> job, boolean startsNow) {

    /**
     * A picked root that an open onboarding job-change quest wants takes
     * that quest's job and starts now; creative starts every change now.
     *
     * @param picked         the picked root's job; empty for a random roll
     * @param onboardingJobs the jobs of the open onboarding job-change quests
     *                       this villager may complete, oldest first
     */
    public static JobChangeDecision of(
            Optional<JobID> picked,
            List<JobID> onboardingJobs,
            boolean creative
    ) {
        Optional<JobID> questJob = picked.flatMap(
                p -> onboardingJobs.stream().filter(p::sameRoot).findFirst()
        );
        return new JobChangeDecision(
                questJob.or(() -> picked),
                creative || questJob.isPresent()
        );
    }

    /**
     * The roots whose pick starts now outside creative: those of the open
     * onboarding job-change quests the villager may complete.
     */
    public static List<String> startingNow(List<JobID> onboardingJobs) {
        return onboardingJobs.stream()
                .map(JobID::rootId)
                .distinct()
                .collect(ImmutableList.toImmutableList());
    }
}

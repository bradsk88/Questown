package ca.bradj.questown.jobs;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Jobs that were split into several jobs, each mapped to the jobs that
 * replace it. Saves that unlocked a split job get every replacement.
 */
public final class SplitJobs {

    private static final Map<JobID, ImmutableList<JobID>> REPLACEMENTS =
            ImmutableMap.of(
                    new JobID("cook", "fish"),
                    ImmutableList.of(
                            new JobID("cook", "cod"),
                            new JobID("cook", "salmon")
                    )
            );

    private SplitJobs() {
    }

    /** Swaps each split job for its replacements, keeping order, no repeats. */
    public static ImmutableList<JobID> withReplacements(
            Collection<JobID> jobs
    ) {
        Set<JobID> replaced = new LinkedHashSet<>();
        for (JobID job : jobs) {
            ImmutableList<JobID> unsplit = ImmutableList.of(job);
            replaced.addAll(REPLACEMENTS.getOrDefault(job, unsplit));
        }
        return ImmutableList.copyOf(replaced);
    }
}

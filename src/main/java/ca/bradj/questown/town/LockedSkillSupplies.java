package ca.bradj.questown.town;

import ca.bradj.questown.jobs.JobID;
import com.google.common.collect.ImmutableSet;

import java.util.Collection;
import java.util.function.Predicate;

/** Which of a villager's locked skills it could start now, with every supply, tool and site already in town. */
public final class LockedSkillSupplies {

    private LockedSkillSupplies() {
    }

    public static ImmutableSet<JobID> stocked(
            Collection<JobID> unlockable,
            Predicate<JobID> unlocked,
            Predicate<JobID> runnable
    ) {
        return unlockable.stream()
                .filter(j -> !unlocked.test(j))
                .filter(runnable)
                .collect(ImmutableSet.toImmutableSet());
    }
}

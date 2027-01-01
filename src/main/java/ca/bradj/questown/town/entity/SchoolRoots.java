package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.PickableRoots;
import com.google.common.collect.ImmutableSet;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The roots a town's school offers: those its job-change quests want and
 * those its villagers got from a random job change roll. The rolled roots
 * are saved, so a root stays discovered after its villager changes job
 * again or leaves the town.
 */
final class SchoolRoots {

    private final Set<String> rolled = new LinkedHashSet<>();

    /**
     * Records the root a random roll gave. A picked root is not a roll.
     *
     * @return true when the root is new to the saved rolls
     */
    boolean recordRoll(
            boolean wasRandomRoll,
            Optional<JobID> taken
    ) {
        if (!wasRandomRoll || taken.isEmpty()) {
            return false;
        }
        return rolled.add(taken.get().rootId());
    }

    void restoreRolled(Collection<String> saved) {
        rolled.clear();
        rolled.addAll(saved);
    }

    ImmutableSet<String> rolled() {
        return ImmutableSet.copyOf(rolled);
    }

    /** See {@link PickableRoots#discoveredAtSchool}. */
    List<String> discoveredAtSchool(
            String currentRoot,
            Collection<String> questRoots,
            Collection<String> registeredRoots
    ) {
        Set<String> discovered = new LinkedHashSet<>(questRoots);
        discovered.addAll(rolled);
        return PickableRoots.discoveredAtSchool(
                discovered, registeredRoots, currentRoot
        );
    }
}

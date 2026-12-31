package ca.bradj.questown.jobs;

import com.google.common.collect.ImmutableList;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The roots a player may pick when changing a villager's profession: the
 * starter roots on the change-profession tab, and the town's discovered
 * roots or a random new one at a school's lectern.
 */
public final class PickableRoots {

    public static final List<String> ROOTS =
            List.of("hunter", "gatherer", "cook");

    /**
     * Sent from a school's lectern: the villager takes a random new root, one
     * no villager holds.
     */
    public static final String RANDOM = "random";

    private PickableRoots() {
    }

    /** The starter roots, except the villager's current one. */
    public static List<String> starters(String currentRoot) {
        return ROOTS.stream()
                .filter(r -> !r.equals(currentRoot))
                .collect(ImmutableList.toImmutableList());
    }

    public static boolean canPickStarter(
            String root,
            String currentRoot
    ) {
        return starters(currentRoot).contains(root);
    }

    /**
     * The discovered roots a school offers this villager, in discovery order:
     * registered roots only, never a starter root nor the villager's own.
     */
    public static List<String> discoveredAtSchool(
            Collection<String> discovered,
            Collection<String> registeredRoots,
            String currentRoot
    ) {
        Set<String> unique = new LinkedHashSet<>(discovered);
        return unique.stream()
                .filter(registeredRoots::contains)
                .filter(r -> !ROOTS.contains(r))
                .filter(r -> !r.equals(currentRoot))
                .collect(ImmutableList.toImmutableList());
    }

    /** A school's buttons: each discovered root, then the random one. */
    public static List<String> atSchool(List<String> discoveredAtSchool) {
        return ImmutableList.<String>builder()
                .addAll(discoveredAtSchool)
                .add(RANDOM)
                .build();
    }

    /**
     * A lectern menu takes a school button's root, and only while the school
     * stands, since a lectern menu can outlive its room.
     */
    public static boolean canPickAtSchool(
            String root,
            List<String> discoveredAtSchool,
            boolean townHasSchool
    ) {
        return townHasSchool && atSchool(discoveredAtSchool).contains(root);
    }

    /** The registered root job with this id, if there is one. */
    public static Optional<JobID> find(
            String root,
            Collection<JobID> rootJobs
    ) {
        return rootJobs.stream()
                .filter(j -> j.rootId().equals(root))
                .findFirst();
    }
}

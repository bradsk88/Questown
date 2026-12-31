package ca.bradj.questown.jobs;

import com.google.common.collect.ImmutableList;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The roots a player may pick when changing a villager's profession: the
 * starter roots on the change-profession tab, and the town's discovered
 * roots or a random new one at a school's lectern.
 */
public final class PickableRoots {

    public static final List<String> ROOTS =
            List.of("hunter", "gatherer", "cook");

    /**
     * A pick for a random root other than the villager's own, preferring one
     * no villager holds.
     */
    public static final String RANDOM = "random";

    /**
     * A pick the server accepts.
     *
     * @param job the picked root's job; empty for {@link #RANDOM}
     */
    public record Pick(Optional<JobID> job) {
    }

    private PickableRoots() {
    }

    /** The starter roots, except the villager's current one. */
    public static List<String> starters(String currentRoot) {
        return ROOTS.stream()
                .filter(r -> !r.equals(currentRoot))
                .collect(ImmutableList.toImmutableList());
    }

    /**
     * The starter roots and a school's discovered roots, once each: every
     * root a change-profession button can show.
     */
    public static List<String> buttonRoots(List<String> discoveredAtSchool) {
        return Stream.concat(ROOTS.stream(), discoveredAtSchool.stream())
                .distinct()
                .toList();
    }

    private static boolean canPickStarter(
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
    private static boolean canPickAtSchool(
            String root,
            List<String> discoveredAtSchool,
            boolean townHasSchool
    ) {
        return townHasSchool && atSchool(discoveredAtSchool).contains(root);
    }

    /**
     * True when a change-root tab offers this root: a school's buttons while
     * the school stands, else the starters.
     */
    public static boolean isOffered(
            String root,
            boolean atSchool,
            String currentRoot,
            List<String> discoveredAtSchool,
            boolean townHasSchool
    ) {
        if (atSchool) {
            return canPickAtSchool(root, discoveredAtSchool, townHasSchool);
        }
        return canPickStarter(root, currentRoot);
    }

    /**
     * The pick for this root: {@link #RANDOM}, or a registered root job.
     * Empty for any other root.
     */
    public static Optional<Pick> resolve(
            String root,
            Collection<JobID> rootJobs
    ) {
        if (RANDOM.equals(root)) {
            return Optional.of(new Pick(Optional.empty()));
        }
        return rootJobs.stream()
                .filter(j -> j.rootId().equals(root))
                .findFirst()
                .map(j -> new Pick(Optional.of(j)));
    }
}

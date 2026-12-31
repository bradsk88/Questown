package ca.bradj.questown.jobs;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The roots a player may pick when changing a villager's profession. A job
 * a job-change quest promises is the only root on offer while it stands.
 */
public final class PickableRoots {

    public static final List<String> ROOTS =
            List.of("hunter", "gatherer", "cook");

    /**
     * Sent from a school's lectern: the villager takes the promised root,
     * else a random new one.
     */
    public static final String SCHOOL = "school";

    private PickableRoots() {
    }

    /** The roots on offer: the promised one alone, else all of them. */
    public static List<String> offered(Optional<String> promisedRoot) {
        return promisedRoot.map(List::of).orElse(ROOTS);
    }

    /**
     * The offered roots and the promised one, once each: every root a
     * change-profession button can show (a school's button stands for the
     * promised root).
     */
    public static List<String> offeredAndPromised(
            Optional<String> promisedRoot
    ) {
        if (promisedRoot.isEmpty() || ROOTS.contains(promisedRoot.get())) {
            return ROOTS;
        }
        return Stream.concat(ROOTS.stream(), promisedRoot.stream()).toList();
    }

    /** A villager can take an offered root, unless it already has it. */
    public static boolean canPick(
            String root,
            Optional<String> promisedRoot,
            String currentRoot
    ) {
        if (promisedRoot.isPresent()) {
            return promisedRoot.get().equals(root);
        }
        return ROOTS.contains(root) && !root.equals(currentRoot);
    }

    /**
     * A menu opened at a school's lectern takes only the school pick, so a
     * lectern never hands out a starter root; and only while the school
     * stands, since a lectern menu can outlive its room.
     */
    public static boolean canPickAtSchool(
            String root,
            boolean townHasSchool
    ) {
        return SCHOOL.equals(root) && townHasSchool;
    }

    /** The registered root job with this id, if it is one of {@link #ROOTS}. */
    public static Optional<JobID> find(
            String root,
            Collection<JobID> rootJobs
    ) {
        if (!ROOTS.contains(root)) {
            return Optional.empty();
        }
        return rootJobs.stream()
                .filter(j -> j.rootId().equals(root))
                .findFirst();
    }
}

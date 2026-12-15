package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.IStatus;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.production.ProductionStatus;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * How a villager's missing item reaches its status tooltip and needs row: shown while the villager is
 * not working, left out while it works or eats.
 */
public final class StatusNeedLine {

    private StatusNeedLine() {
    }

    /** True while working (at the job, walking to it, or away on a trip) or eating. */
    public static boolean isWorking(@Nullable IStatus<?> status) {
        return status instanceof ProductionStatus ps && (ps.isWorkingOnProduction() || ps.isGoingToJobsite()
                || ProductionStatus.WAITING_FOR_TIMED_STATE.equals(ps));
    }

    /** A special job never keeps its own lines, even while working; dining always does. */
    public static boolean keepsOwnLines(
            boolean working,
            boolean specialJob,
            boolean dining
    ) {
        return (working && !specialJob) || dining;
    }

    public static <T> List<T> lines(List<T> base, @Nullable T needLine, boolean keepOwnLines) {
        if (needLine == null || keepOwnLines) {
            return base;
        }
        List<T> out = new ArrayList<>();
        if (!base.isEmpty()) {
            out.add(base.get(0));
        }
        out.add(needLine);
        return out;
    }

    public static <T> List<T> neededItems(List<T> jobWants, @Nullable T unmetItem, boolean keepOwnLines) {
        if (unmetItem == null || keepOwnLines) {
            return jobWants;
        }
        return List.of(unmetItem);
    }

    /** For a relaxing villager: a skill it could unlock now whose supplies, tools and site are all in town. */
    public static Optional<JobID> lockedSkill(
            Collection<JobID> unlockable,
            Predicate<JobID> unlocked,
            Set<JobID> runnable
    ) {
        return unlockable.stream()
                .filter(j -> !unlocked.test(j))
                .filter(runnable::contains)
                .min(Comparator.comparing(JobID::toString));
    }
}

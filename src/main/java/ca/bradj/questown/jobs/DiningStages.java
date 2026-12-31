package ca.bradj.questown.jobs;

import ca.bradj.questown.jobs.declarative.DinerNoTableWork;
import ca.bradj.questown.jobs.declarative.DinerWork;
import ca.bradj.questown.jobs.declarative.meta.DinerRawFoodWork;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;

/**
 * Which diner a hungry villager starts next: one that left a diner still
 * hungry moves down a stage (table, no table, raw food).
 */
public final class DiningStages {

    private DiningStages() {
    }

    /** The diner to start, or null once raw food has failed too. */
    public static @Nullable JobID next(
            JobID leaving,
            boolean hasDiningRoom
    ) {
        String root = leaving.rootId();
        return switch (leaving.jobId()) {
            case DinerWork.ID -> new JobID(root, DinerNoTableWork.ID);
            case DinerNoTableWork.ID -> new JobID(root, DinerRawFoodWork.ID);
            case DinerRawFoodWork.ID -> null;
            default -> new JobID(root, hasDiningRoom ? DinerWork.ID : DinerNoTableWork.ID);
        };
    }

    /**
     * The diner a hungry villager starts next, or null when it isn't hungry,
     * just gave up on dining, or raw food has failed too.
     */
    public static @Nullable JobID nextIfHungry(
            JobID leaving,
            boolean hungry,
            boolean gaveUpDiningRecently,
            BooleanSupplier hasDiningRoom
    ) {
        if (!hungry || gaveUpDiningRecently) {
            return null;
        }
        return next(leaving, hasDiningRoom.getAsBoolean());
    }

    /** A diner that is no longer hungry has finished eating. */
    public static boolean finishedEating(JobID current, boolean hungry) {
        return isDiner(current) && !hungry;
    }

    /**
     * Whether the board may send this villager to downtime. A hungry diner
     * moves down a stage instead.
     */
    public static boolean downtimeMayInterrupt(JobID current, boolean hungry) {
        return !(hungry && isDiner(current));
    }

    public static boolean isDiner(JobID job) {
        return switch (job.jobId()) {
            case DinerWork.ID, DinerNoTableWork.ID, DinerRawFoodWork.ID -> true;
            default -> false;
        };
    }
}

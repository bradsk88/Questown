package ca.bradj.questown.mobs.visitor;

import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

/**
 * Counts failed unstick shoves per walk target, not per walk: a walk ends every few thousand ticks
 * (and after every shove that clears the path), so a per-walk count never reached the limit.
 * Once a villager gives up on a target, it keeps its can't-reach bubble while it retries that target.
 */
public final class UnstickBudget {

    /** Unstick shoves allowed before a villager gives up on a target it can't follow its path to. */
    static final int MAX_UNSTICK_ATTEMPTS = 3;
    /** Targets closer together than this (squared) count as the same target. */
    private static final double SAME_TARGET_DIST_SQR = 4.0;

    @Nullable
    private BlockPos target;
    private int failedUnsticks;
    @Nullable
    private BlockPos gaveUpOn;

    /** A walk to {@code newTarget} starts. A different target gets every shove again. */
    public void startWalk(BlockPos newTarget) {
        if (target == null || !isSame(target, newTarget)) {
            target = newTarget;
            failedUnsticks = 0;
        }
    }

    /** A hard shove didn't get the villager moving. */
    public void failedUnstick() {
        failedUnsticks++;
    }

    /** True once the shoves for the current target are used up. */
    public boolean isSpent() {
        return failedUnsticks >= MAX_UNSTICK_ATTEMPTS;
    }

    /** The villager gives up on the current target: the bubble goes up and it may try again. */
    public void giveUp() {
        gaveUpOn = target;
        failedUnsticks = 0;
    }

    /**
     * A path that claims to reach {@code pathTarget} was found. False while that is the target
     * the villager gave up on: such a path is exactly the one it couldn't follow.
     */
    public boolean pathClearsBubble(BlockPos pathTarget) {
        if (gaveUpOn != null && isSame(gaveUpOn, pathTarget)) {
            return false;
        }
        gaveUpOn = null;
        return true;
    }

    /** The villager got there, or was moved somewhere else: start over. */
    public void reset() {
        target = null;
        failedUnsticks = 0;
        gaveUpOn = null;
    }

    private static boolean isSame(BlockPos a, BlockPos b) {
        return a.distSqr(b) <= SAME_TARGET_DIST_SQR;
    }
}

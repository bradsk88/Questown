package ca.bradj.questown.mobs.visitor;

/**
 * Keeps a shown need bubble up until its cause has been gone for {@link #HOLD_TICKS}, so a need
 * that comes and goes with the job status doesn't blink. A villager that starts working clears it
 * at once.
 */
public class NeedHold {

    /** Longer than the 50 s a storage-blocked villager spends looking for work between NO_SPACE spells. */
    public static final long HOLD_TICKS = 1200;

    private long lastShownTick = Long.MIN_VALUE;
    private boolean clearPending;

    /** The need is (still) true at this tick. */
    public void shown(long tick) {
        lastShownTick = tick;
        clearPending = false;
    }

    /** Whether a clear asked for at this tick may happen now. If not, it waits for {@link #clearDue}. */
    public boolean mayClear(long tick, boolean working) {
        clearPending = !working && held(tick);
        return !clearPending;
    }

    /** Whether a clear that had to wait may happen now. */
    public boolean clearDue(long tick, boolean working) {
        if (!clearPending) {
            return false;
        }
        return mayClear(tick, working);
    }

    private boolean held(long tick) {
        return lastShownTick != Long.MIN_VALUE && tick - lastShownTick < HOLD_TICKS;
    }
}

package ca.bradj.questown.mobs.visitor;

/**
 * Keeps a shown need bubble up until its cause has been gone for {@link #HOLD_TICKS}, so a need
 * that comes and goes with the job status doesn't blink. The caller says when a clear may skip the
 * hold (a villager working, relaxing or eating). Show it every tick its cause holds.
 */
public class NeedHold {

    /** Longer than the 50 s a storage-blocked villager spends looking for work between NO_SPACE spells. */
    public static final long HOLD_TICKS = 1200;

    private long lastShownTick = Long.MIN_VALUE;
    private boolean clearPending;

    /**
     * Whether clearing the shown need may skip the hold. A relaxing or eating villager shows no item
     * or room bubble, but keeps a storage bubble, which comes back each time it tries to work.
     */
    public static boolean clearsAtOnce(TownieNeed shown, boolean resting, boolean working) {
        return clearsAtOnce(shown, resting, working, false);
    }

    /** As above; a storage bubble also clears at once when a town chest has a free slot again. */
    public static boolean clearsAtOnce(TownieNeed shown, boolean resting, boolean working, boolean storageHasRoom) {
        if (shown == TownieNeed.NO_STORAGE && storageHasRoom) {
            return true;
        }
        if (resting) {
            return shown == TownieNeed.UNMET_ITEM || shown == TownieNeed.MISSING_ROOM;
        }
        return working;
    }

    /** The need is (still) true at this tick. */
    public void shown(long tick) {
        lastShownTick = tick;
        clearPending = false;
    }

    /** Whether a clear asked for at this tick may happen now. If not, it waits for {@link #clearDue}. */
    public boolean mayClear(long tick, boolean atOnce) {
        clearPending = !atOnce && held(tick);
        return !clearPending;
    }

    /** Whether a clear that had to wait may happen now. */
    public boolean clearDue(long tick, boolean atOnce) {
        if (!clearPending) {
            return false;
        }
        return mayClear(tick, atOnce);
    }

    private boolean held(long tick) {
        return lastShownTick != Long.MIN_VALUE && tick - lastShownTick < HOLD_TICKS;
    }
}

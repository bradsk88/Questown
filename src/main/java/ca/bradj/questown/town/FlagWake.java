package ca.bradj.questown.town;

/** What a flag's tick does about the game time that passed since its last tick. */
public final class FlagWake {

    public enum Action {
        /** Time passed normally: move the reference tick to now. */
        KEEP_TIME,
        /** The town was ticking a moment ago, so the jump is a sleep or /time set: move the reference tick, no warp. */
        TIME_JUMP,
        /** A real absence: catch the town up with a warp. */
        ABSENCE,
        /** An absence, but the rooms aren't rebuilt since the load yet. Ask again next tick. */
        WAIT_FOR_ROOMS
    }

    private static final long WAKE_THRESHOLD_TICKS = 10;
    private static final long AWAKE_WINDOW_MS = 5000;

    private boolean initialized = false;
    private long lastTickWallMs = 0;

    /** The flag has decided what the time since its load means. A reloaded flag hasn't until its rooms are back. */
    public boolean hasWoken() {
        return initialized;
    }

    /** A new flag's first tick: its clock starts here. */
    public void onFirstTick(long nowMs) {
        initialized = true;
        lastTickWallMs = nowMs;
    }

    /**
     * @param ticksSinceLastTick game ticks since the stored reference tick
     * @param roomsScanned       the rooms have been rebuilt since the flag loaded. Only doors are saved, so
     *                           until then the town has no rooms, and a warp would find no job blocks.
     */
    public Action onTick(long ticksSinceLastTick, long nowMs, boolean roomsScanned) {
        boolean waking = ticksSinceLastTick > WAKE_THRESHOLD_TICKS || !initialized;
        boolean townAwake = lastTickWallMs != 0 && (nowMs - lastTickWallMs) < AWAKE_WINDOW_MS;
        if (waking && !townAwake && !roomsScanned) {
            // Record nothing, so the next tick still sees the absence.
            return Action.WAIT_FOR_ROOMS;
        }
        initialized = true;
        lastTickWallMs = nowMs;
        if (!waking) {
            return Action.KEEP_TIME;
        }
        return townAwake ? Action.TIME_JUMP : Action.ABSENCE;
    }
}

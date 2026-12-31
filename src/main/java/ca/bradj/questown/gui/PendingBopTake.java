package ca.bradj.questown.gui;

import net.minecraft.core.BlockPos;

/**
 * A Block of Progress take that waits on the server. One take waits at a
 * time; a {@link ca.bradj.questown.core.network.SyncBopDepositsMessage} for
 * the same flag ends the wait.
 */
final class PendingBopTake {

    private boolean awaitingServer;

    static boolean isShownFor(int blocks) {
        return blocks > 0;
    }

    boolean allowsAnotherTake() {
        return !awaitingServer;
    }

    /** Whether to ask the server for a block now; true starts the wait. */
    boolean tryStartTake(int blocks) {
        if (awaitingServer || !isShownFor(blocks)) {
            return false;
        }
        awaitingServer = true;
        return true;
    }

    /** Whether the synced data is for the open flag; if so, the wait ends. */
    boolean acceptSync(BlockPos openFlag, BlockPos syncedFlag) {
        if (!openFlag.equals(syncedFlag)) {
            return false;
        }
        awaitingServer = false;
        return true;
    }

    /** Ends the wait with no answer, so a lost reply can't lock the take. */
    void cancelWait() {
        awaitingServer = false;
    }
}

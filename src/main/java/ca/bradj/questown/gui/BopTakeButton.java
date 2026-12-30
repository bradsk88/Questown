package ca.bradj.questown.gui;

/**
 * The Blocks of Progress tab's take button. One take waits on the server at
 * a time; the server's deposit sync frees the button for the next one.
 */
final class BopTakeButton {

    private boolean awaitingServer;

    static boolean shows(int blocks) {
        return blocks > 0;
    }

    boolean active() {
        return !awaitingServer;
    }

    /** Whether this press should ask the server for a block. */
    boolean press(int blocks) {
        if (awaitingServer || !shows(blocks)) {
            return false;
        }
        awaitingServer = true;
        return true;
    }

    void onDepositsSynced() {
        awaitingServer = false;
    }
}

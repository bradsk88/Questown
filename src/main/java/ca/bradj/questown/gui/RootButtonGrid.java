package ca.bradj.questown.gui;

/**
 * Where the change-root tab draws its root buttons: rows of up to
 * {@link #PER_ROW}, the last row on the tab's button line and earlier rows
 * above it, so no row reaches the player's inventory below.
 */
final class RootButtonGrid {

    static final int SIZE = 20;
    private static final int PER_ROW = 7;
    private static final int STEP = SIZE + 2;

    private RootButtonGrid() {
    }

    static int x(
            int left,
            int index
    ) {
        return left + (index % PER_ROW) * STEP;
    }

    static int y(
            int buttonLine,
            int index,
            int count
    ) {
        int rows = (count + PER_ROW - 1) / PER_ROW;
        int rowsBelow = rows - 1 - index / PER_ROW;
        return buttonLine - rowsBelow * STEP;
    }
}

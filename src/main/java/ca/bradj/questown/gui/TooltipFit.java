package ca.bradj.questown.gui;

/**
 * How wide a tooltip's lines may be so the box stays on screen. Vanilla draws the text
 * 12px right of the cursor, or flips it 28px plus its width to the left when it would pass the
 * right edge; the box border adds 3px on each side.
 */
public final class TooltipFit {

    public static final int MAX_WIDTH = 200;
    // Below this a word per line is worse than a box that runs off the edge.
    static final int MIN_WIDTH = 60;

    private TooltipFit() {
    }

    public static int maxLineWidth(int screenWidth, int mouseX) {
        int right = screenWidth - mouseX - 15;
        int left = mouseX - 19;
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, Math.max(left, right)));
    }
}

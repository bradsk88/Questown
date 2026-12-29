package ca.bradj.questown.gui;

/** The Blocks of Progress tab's top row: a few blocks as icons, more as "N x" and one icon. */
final class BopIconRow {

    static final int MAX_ICONS = 5;

    private BopIconRow() {
    }

    static boolean showsCount(int blocks) {
        return blocks > MAX_ICONS;
    }

    static int icons(int blocks) {
        return showsCount(blocks) ? 1 : Math.max(0, blocks);
    }
}

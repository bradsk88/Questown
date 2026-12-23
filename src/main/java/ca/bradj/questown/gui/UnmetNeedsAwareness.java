package ca.bradj.questown.gui;

import java.util.Collection;

/** The Awareness advancement ("Learn about the unmet needs of your villagers"): granted when the player opens the economics tab and sees a need. */
public final class UnmetNeedsAwareness {

    /** An item needed more often than this counts as an unmet need worth the advancement. */
    static final int TIMES_NEEDED_OVER = 4;

    private UnmetNeedsAwareness() {
    }

    public static boolean shouldGrant(Collection<ItemEconomicsData> shown) {
        return shown.stream().anyMatch(v -> v.timesNeeded() > TIMES_NEEDED_OVER);
    }
}

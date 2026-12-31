package ca.bradj.questown.core.network;

import ca.bradj.questown.gui.BopSource;

/** Whether the server takes a change-profession pick, or why not. */
enum JobRootPickCheck {
    TAKEN,
    VILLAGER_NOT_IN_TOWN,
    CHANGE_TAB_HIDDEN,
    ROOT_NOT_OFFERED,
    BOP_SOURCE_CHANGED;

    /**
     * A pick is taken for a villager still in the town, from a tab the town
     * shows (a school's tab shows while onboarding hides the starter tab),
     * for a root that tab offers, paid from the Block of Progress source the
     * screen showed.
     */
    static JobRootPickCheck of(
            boolean villagerInTown,
            boolean atSchool,
            boolean changeTabHidden,
            boolean rootOffered,
            BopSource shownBopSource,
            BopSource serverBopSource
    ) {
        if (!villagerInTown) {
            return VILLAGER_NOT_IN_TOWN;
        }
        if (!atSchool && changeTabHidden) {
            return CHANGE_TAB_HIDDEN;
        }
        if (!rootOffered) {
            return ROOT_NOT_OFFERED;
        }
        if (shownBopSource != serverBopSource) {
            return BOP_SOURCE_CHANGED;
        }
        return TAKEN;
    }
}

package ca.bradj.questown.gui;

/** Where a job change's Block of Progress comes from. */
public enum BopSource {
    /** The change-job panel's slot. */
    SLOT,
    /** The stack in the player's main hand. */
    HAND,
    /** The flag's pool. */
    FLAG,
    NONE;

    /**
     * The panel's slot first, then the player's hand where it spends first
     * (a school's lectern), then the flag's pool where the panel offers it.
     */
    public static BopSource choose(
            boolean slotHasBop,
            boolean spendsHandFirst,
            boolean handHasBop,
            boolean flagOffered
    ) {
        if (slotHasBop) {
            return SLOT;
        }
        if (spendsHandFirst && handHasBop) {
            return HAND;
        }
        if (flagOffered) {
            return FLAG;
        }
        return NONE;
    }
}

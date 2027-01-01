package ca.bradj.questown.gui;

/** Where a job change's Block of Progress comes from. */
public enum BopSource {
    /** The {@link JobChangeConfirmMenu}'s Block of Progress slot. */
    SLOT,
    /** The stack in the player's main hand. */
    HAND,
    /** The flag's pool. */
    FLAG,
    NONE;

    /** A school's lectern spends the player's hand before the flag's pool. */
    static boolean spendsHandFirst(RootChoices choices) {
        return choices == RootChoices.DISCOVERED_OR_RANDOM;
    }

    /**
     * The {@link JobChangeConfirmMenu}'s slot first, then the player's
     * hand where it spends first, then the flag's pool where the menu
     * offers it.
     */
    static BopSource choose(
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

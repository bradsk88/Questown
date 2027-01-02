package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.PickableRoots;

/** Which roots a villager's change-root tab offers. */
public enum RootChoices {
    /** The starter roots in {@link PickableRoots#ROOTS}. */
    STARTERS,
    /**
     * The town's discovered roots and a random new one. The server accepts
     * a pick only while the villager's town has a school.
     */
    DISCOVERED_OR_RANDOM
}

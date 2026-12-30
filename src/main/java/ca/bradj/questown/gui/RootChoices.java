package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.PickableRoots;

/** Which roots a villager's change-root tab offers. */
public enum RootChoices {
    /**
     * The starter roots in {@link PickableRoots#ROOTS}; only the promised one
     * while a quest promises it.
     */
    STARTERS,
    /**
     * One button: the promised root, else a random new one. The server
     * accepts the pick only while the villager's town has a school.
     */
    PROMISED_OR_RANDOM
}

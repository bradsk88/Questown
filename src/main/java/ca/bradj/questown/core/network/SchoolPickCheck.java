package ca.bradj.questown.core.network;

import net.minecraft.core.BlockPos;

import java.util.Optional;

/** Whether the server opens a villager's school pick, or why not. */
enum SchoolPickCheck {
    OPENS,
    NO_CHANGE_TAB_OFFERING_IT,
    VILLAGER_NOT_FOUND,
    VILLAGER_OF_ANOTHER_TOWN,
    JOB_CHANGE_HIDDEN,
    NO_SCHOOL;

    /**
     * The school pick opens from the villager's change-root tab when the
     * villager can choose a job at the school: only for a villager of the
     * town whose flag is at {@code flagPos}, while that town shows the
     * villager job changes and has a school.
     */
    static SchoolPickCheck of(
            boolean changeTabOffersIt,
            BlockPos flagPos,
            Optional<BlockPos> villagerFlagPos,
            boolean jobChangeHidden,
            boolean townHasSchool
    ) {
        if (!changeTabOffersIt) {
            return NO_CHANGE_TAB_OFFERING_IT;
        }
        if (villagerFlagPos.isEmpty()) {
            return VILLAGER_NOT_FOUND;
        }
        if (!villagerFlagPos.get().equals(flagPos)) {
            return VILLAGER_OF_ANOTHER_TOWN;
        }
        if (jobChangeHidden) {
            return JOB_CHANGE_HIDDEN;
        }
        if (!townHasSchool) {
            return NO_SCHOOL;
        }
        return OPENS;
    }
}

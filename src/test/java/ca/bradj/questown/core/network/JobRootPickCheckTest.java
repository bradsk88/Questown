package ca.bradj.questown.core.network;

import ca.bradj.questown.gui.BopSource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class JobRootPickCheckTest {

    @ParameterizedTest(name = "{6}")
    @CsvSource({
            "true, false, false, true, SLOT, SLOT, TAKEN, "
                    + "a starter pick paid from the slot it showed",
            "false, false, false, true, SLOT, SLOT, VILLAGER_NOT_IN_TOWN, "
                    + "a villager who left the town keeps its job",
            "true, false, true, true, FLAG, FLAG, CHANGE_TAB_HIDDEN, "
                    + "a hidden starter tab takes no pick",
            "true, true, true, true, HAND, HAND, TAKEN, "
                    + "a school takes picks while onboarding hides the tab",
            "true, true, false, false, HAND, HAND, ROOT_NOT_OFFERED, "
                    + "a root the tab doesn't offer is refused",
            "true, false, false, true, SLOT, FLAG, BOP_SOURCE_CHANGED, "
                    + "a pick never pays from a source the screen didn't show",
            "true, true, false, true, HAND, HAND, TAKEN, "
                    + "a school pick paid from the hand it showed",
    })
    void aPickIsTakenOnlyForItsTownFromAShownTabAndTheShownBop(
            boolean villagerInTown,
            boolean atSchool,
            boolean changeTabHidden,
            boolean rootOffered,
            BopSource shown,
            BopSource server,
            JobRootPickCheck expected,
            String why
    ) {
        Assertions.assertEquals(
                expected,
                JobRootPickCheck.of(
                        villagerInTown, atSchool, changeTabHidden,
                        rootOffered, shown, server
                ),
                why
        );
    }
}

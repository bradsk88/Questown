package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BopSourceTest {

    @ParameterizedTest(name = "{4}: {5}")
    @CsvSource({
            "true, true, true, true, SLOT, the slot comes first",
            "false, true, true, true, HAND, a lectern spends the hand next",
            "false, true, false, true, FLAG, an empty hand falls to the flag",
            "false, true, false, false, NONE, nothing to spend",
            "false, false, true, true, FLAG, the flag menu ignores the hand",
            "false, false, true, false, NONE, "
                    + "the villager menu ignores the hand",
            "true, false, false, false, SLOT, the slot alone",
    })
    void slotThenHandWhereItSpendsFirstThenTheFlag(
            boolean slotHasBop,
            boolean spendsHandFirst,
            boolean handHasBop,
            boolean flagOffered,
            BopSource expected,
            String reason
    ) {
        Assertions.assertEquals(
                expected,
                BopSource.choose(
                        slotHasBop, spendsHandFirst, handHasBop, flagOffered
                ),
                reason
        );
    }

    @ParameterizedTest
    @CsvSource({
            "DISCOVERED_OR_RANDOM, true",
            "STARTERS, false",
    })
    void onlyTheLecternSpendsTheHandFirst(
            RootChoices choices,
            boolean expected
    ) {
        Assertions.assertEquals(expected, BopSource.spendsHandFirst(choices));
    }
}

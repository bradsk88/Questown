package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BopSourceTest {

    @ParameterizedTest
    @CsvSource({
            "true, true, true, true, SLOT",
            "false, true, true, true, HAND",
            "false, true, false, true, FLAG",
            "false, true, false, false, NONE",
            "false, false, true, true, FLAG",
            "false, false, true, false, NONE",
            "true, false, false, false, SLOT",
    })
    void slotThenHandWhereItSpendsFirstThenTheFlag(
            boolean slotHasBop,
            boolean spendsHandFirst,
            boolean handHasBop,
            boolean flagOffered,
            BopSource expected
    ) {
        Assertions.assertEquals(
                expected,
                BopSource.choose(
                        slotHasBop, spendsHandFirst, handHasBop, flagOffered
                )
        );
    }
}

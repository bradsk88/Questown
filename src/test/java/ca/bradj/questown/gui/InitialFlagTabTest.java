package ca.bradj.questown.gui;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InitialFlagTabTest {

    @ParameterizedTest(name = "{6}")
    @CsvSource({
            "true,  true,  true,  true,  true,  gift,"
                    + " an unclaimed gift opens before everything else",
            "true,  false, false, false, false, gift,"
                    + " an unclaimed gift opens with nothing else to see",
            "false, true,  true,  false, true,  blocks_of_progress,"
                    + " a full flag opens Blocks of Progress",
            "false, false, true,  true,  true,  villagers,"
                    + " an unseen villagers tab beats Blocks of Progress",
            "false, false, false, true,  true,  blocks_of_progress,"
                    + " an unseen Blocks of Progress tab beats quests",
            "false, false, false, false, true,  quests,"
                    + " a quests dot opens quests",
            "false, false, false, false, false, villagers,"
                    + " with nothing to see the flag opens villagers",
    })
    void flagOpensOnTheTabThatNeedsThePlayerMost(
            boolean showGiftTab,
            boolean bopFull,
            boolean villagersDot,
            boolean bopUnseen,
            boolean questsDot,
            String expectedTab,
            String why
    ) {
        assertEquals(expectedTab, FlagTabs.initialFlagTab(
                showGiftTab, bopFull, villagersDot, bopUnseen, questsDot
        ));
    }
}

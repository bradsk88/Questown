package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class QuestCardTooltipTest {

    @Test
    void theFullTitle_comesAboveTheInstructions() {
        List<String> instructions = List.of("Upgrade an existing room", "by adding the blocks shown here");

        Assertions.assertEquals(
                List.of("Small Storeroom -> Storeroom", "Upgrade an existing room", "by adding the blocks shown here"),
                QuestCardTooltip.withFullTitle("Small Storeroom -> Storeroom", instructions)
        );
    }

    @Test
    void aCardWithNoTooltip_showsJustTheTitle() {
        Assertions.assertEquals(
                List.of("Small Storeroom -> Storeroom"),
                QuestCardTooltip.withFullTitle("Small Storeroom -> Storeroom", null)
        );
    }
}

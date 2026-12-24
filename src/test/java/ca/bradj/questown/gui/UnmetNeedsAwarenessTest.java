package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class UnmetNeedsAwarenessTest {

    @Test
    void grantedWhenTheTabShowsAnItemNeededOftenEnough() {
        Assertions.assertTrue(UnmetNeedsAwareness.shouldGrant(List.of(
                new ItemEconomicsData("minecraft:coal", 2),
                new ItemEconomicsData("#questown:swords", 5)
        )));
    }

    @Test
    void notGrantedForSmallNeeds() {
        Assertions.assertFalse(UnmetNeedsAwareness.shouldGrant(List.of(new ItemEconomicsData("minecraft:coal", 4))));
        Assertions.assertFalse(UnmetNeedsAwareness.shouldGrant(List.of()));
    }
}

package ca.bradj.questown.gui;

import com.google.common.collect.ImmutableList;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EconomicsCardOrderTest {

    private static final String FOOD = "#questown:villager_food";
    private static final String PLANKS_KEY = "#minecraft:planks";
    private static final String LEATHER_KEY = "minecraft:leather";
    private static final ItemEconomicsData SWORDS = new ItemEconomicsData("#questown:swords", 9);
    private static final ItemEconomicsData FOOD_NEED = new ItemEconomicsData(FOOD, 3);
    private static final ItemEconomicsData COAL = new ItemEconomicsData("minecraft:coal", 1);
    private static final ItemEconomicsData PLANKS =
            new ItemEconomicsData(PLANKS_KEY, 2);
    private static final ItemEconomicsData NO_LEATHER_YET =
            new ItemEconomicsData(LEATHER_KEY, 0);

    @Test
    void theFreeFoodCardStaysInRowOneWhileTheClaimIsOpen() {
        assertEquals(ImmutableList.of(FOOD_NEED, SWORDS, COAL),
                EconomicsCardOrder.order(
                        ImmutableList.of(SWORDS, FOOD_NEED, COAL),
                        ImmutableList.of(), true, FOOD));
    }

    @Test
    void afterTheClaimTheRankingIsUntouched() {
        assertEquals(ImmutableList.of(SWORDS, FOOD_NEED, COAL),
                EconomicsCardOrder.order(
                        ImmutableList.of(SWORDS, FOOD_NEED, COAL),
                        ImmutableList.of(), false, FOOD));
    }

    @Test
    void noFoodNeedNoChange() {
        assertEquals(ImmutableList.of(SWORDS, COAL),
                EconomicsCardOrder.order(ImmutableList.of(SWORDS, COAL),
                        ImmutableList.of(), true, FOOD));
    }

    @Test
    void questItemsLeadEvenWhenLessNeededThanTheRest_soTheGapIsSeenFirst() {
        assertEquals(ImmutableList.of(PLANKS, SWORDS, COAL),
                EconomicsCardOrder.order(ImmutableList.of(SWORDS, PLANKS, COAL),
                        ImmutableList.of(PLANKS_KEY), false, FOOD));
    }

    @Test
    void aQuestItemNoVillagerNeededYetGetsACardWithCountZero() {
        assertEquals(ImmutableList.of(PLANKS, NO_LEATHER_YET, SWORDS),
                EconomicsCardOrder.order(ImmutableList.of(SWORDS, PLANKS),
                        ImmutableList.of(LEATHER_KEY, PLANKS_KEY),
                        false, FOOD));
    }

    @Test
    void questItemsComeBeforeTheFreeFoodCard_soTheyAreAheadOfAllOthers() {
        assertEquals(ImmutableList.of(NO_LEATHER_YET, FOOD_NEED, SWORDS),
                EconomicsCardOrder.order(ImmutableList.of(SWORDS, FOOD_NEED),
                        ImmutableList.of(LEATHER_KEY), true, FOOD));
    }
}

package ca.bradj.questown.gui;

import com.google.common.collect.ImmutableList;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EconomicsCardOrderTest {

    private static final String FOOD = "#questown:villager_food";
    private static final String PLANKS_KEY = "#minecraft:planks";
    private static final String LEATHER_KEY = "minecraft:leather";
    private static final ItemEconomicsData SWORDS =
            new ItemEconomicsData("#questown:swords", 9);
    private static final ItemEconomicsData FOOD_NEED =
            new ItemEconomicsData(FOOD, 3);
    private static final ItemEconomicsData COAL =
            new ItemEconomicsData("minecraft:coal", 1);
    private static final ItemEconomicsData PLANKS =
            new ItemEconomicsData(PLANKS_KEY, 2);
    private static final ItemEconomicsData NO_LEATHER_YET =
            new ItemEconomicsData(LEATHER_KEY, 0);

    static Stream<Arguments> orders() {
        return Stream.of(
                Arguments.of(
                        "without quest items the ranking is untouched",
                        List.of(SWORDS, FOOD_NEED, COAL), List.of(),
                        List.of(SWORDS, FOOD_NEED, COAL)
                ),
                Arguments.of(
                        "a quest item leads even when less needed,"
                                + " so the gap is seen first",
                        List.of(SWORDS, PLANKS, COAL), List.of(PLANKS_KEY),
                        List.of(PLANKS, SWORDS, COAL)
                ),
                Arguments.of(
                        "a quest item no villager needed yet gets a card"
                                + " with count 0, so the player sees the"
                                + " quest wants it",
                        List.of(SWORDS, PLANKS),
                        List.of(LEATHER_KEY, PLANKS_KEY),
                        List.of(PLANKS, NO_LEATHER_YET, SWORDS)
                ),
                Arguments.of(
                        "food keeps its ordinary place after quest items",
                        List.of(SWORDS, FOOD_NEED), List.of(LEATHER_KEY),
                        List.of(NO_LEATHER_YET, SWORDS, FOOD_NEED)
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("orders")
    void ordersTheCards(
            String why,
            List<ItemEconomicsData> ranked,
            List<String> neededForQuest,
            List<ItemEconomicsData> expected
    ) {
        ImmutableList<ItemEconomicsData> ordered = EconomicsCardOrder.order(
                ImmutableList.copyOf(ranked), neededForQuest
        );

        assertEquals(expected, ordered, why);
    }
}

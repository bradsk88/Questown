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
                        "the free food card stays in row one"
                                + " while the claim is open",
                        List.of(SWORDS, FOOD_NEED, COAL), List.of(), true,
                        List.of(FOOD_NEED, SWORDS, COAL)
                ),
                Arguments.of(
                        "after the claim the ranking is untouched",
                        List.of(SWORDS, FOOD_NEED, COAL), List.of(), false,
                        List.of(SWORDS, FOOD_NEED, COAL)
                ),
                Arguments.of(
                        "no food need, so nothing moves",
                        List.of(SWORDS, COAL), List.of(), true,
                        List.of(SWORDS, COAL)
                ),
                Arguments.of(
                        "a quest item leads even when less needed,"
                                + " so the gap is seen first",
                        List.of(SWORDS, PLANKS, COAL), List.of(PLANKS_KEY),
                        false,
                        List.of(PLANKS, SWORDS, COAL)
                ),
                Arguments.of(
                        "a quest item no villager needed yet gets a card"
                                + " with count 0, so the player sees the"
                                + " quest wants it",
                        List.of(SWORDS, PLANKS),
                        List.of(LEATHER_KEY, PLANKS_KEY), false,
                        List.of(PLANKS, NO_LEATHER_YET, SWORDS)
                ),
                Arguments.of(
                        "quest items come before the free food card,"
                                + " so they are ahead of all others",
                        List.of(SWORDS, FOOD_NEED), List.of(LEATHER_KEY),
                        true,
                        List.of(NO_LEATHER_YET, FOOD_NEED, SWORDS)
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("orders")
    void ordersTheCards(
            String why,
            List<ItemEconomicsData> ranked,
            List<String> neededForQuest,
            boolean pinFood,
            List<ItemEconomicsData> expected
    ) {
        ImmutableList<ItemEconomicsData> ordered = EconomicsCardOrder.order(
                ImmutableList.copyOf(ranked), neededForQuest, pinFood, FOOD
        );

        assertEquals(expected, ordered, why);
    }
}

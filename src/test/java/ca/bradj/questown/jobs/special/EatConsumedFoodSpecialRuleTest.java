package ca.bradj.questown.jobs.special;

import ca.bradj.questown.integration.jobs.AfterCycleEvent;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import com.google.common.collect.ImmutableList;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

class EatConsumedFoodSpecialRuleTest {

    // Unit tests load no item tags, so vanilla items stand in for each kind of food.
    private static final Item SNACK = Items.BREAD;
    private static final Item MEAL = Items.COOKED_BEEF;
    private static final EatConsumedFoodSpecialRule.FillOf FILL_OF = stack ->
            Map.of(SNACK, FoodValues.HALF_MEAL, MEAL, FoodValues.FULL_MEAL)
               .getOrDefault(stack.getItem(), FoodValues.NOT_FOOD);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    static Stream<Arguments> packedFoods() {
        return Stream.of(
                Arguments.of("snack", SNACK, FoodValues.HALF_MEAL),
                Arguments.of("meal", MEAL, FoodValues.FULL_MEAL)
        );
    }

    @ParameterizedTest(name = "{0} fills {2}")
    @MethodSource("packedFoods")
    void tripThatPackedOneFood_feedsThatFoodsOwnValue(
            String name,
            Item packed,
            float expectedFill
    ) {
        Assertions.assertEquals(List.of(expectedFill), fillsEatenAfterCycle(packed));
    }

    @Test
    void eachConsumedFoodItem_isEatenOnce_whateverItCameBackWith() {
        Assertions.assertEquals(
                List.of(FoodValues.HALF_MEAL, FoodValues.FULL_MEAL),
                fillsEatenAfterCycle(SNACK, Items.STONE_SWORD, MEAL)
        );
    }

    @Test
    void cycleThatUsedNoFood_eatsNothing_andReportsThatTheRuleDidNothing() {
        List<Float> eaten = new ArrayList<>();

        Boolean out = runCycle(eaten, Items.STONE_SWORD);

        Assertions.assertNull(out);
        Assertions.assertTrue(eaten.isEmpty());
    }

    private static List<Float> fillsEatenAfterCycle(Item... consumed) {
        List<Float> eaten = new ArrayList<>();
        runCycle(eaten, consumed);
        return eaten;
    }

    private static Boolean runCycle(List<Float> eaten, Item... consumed) {
        ImmutableList<MCHeldItem> items = Arrays.stream(consumed)
                                                .map(MCHeldItem::fromTown)
                                                .collect(ImmutableList.toImmutableList());
        AfterCycleEvent<Boolean> event = new AfterCycleEvent<>(items, (ctx, fill) -> {
            eaten.add(fill);
            return ctx;
        });
        return new EatConsumedFoodSpecialRule(FILL_OF).afterCycleCompleted(true, event);
    }
}

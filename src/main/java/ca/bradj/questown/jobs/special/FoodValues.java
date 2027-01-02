package ca.bradj.questown.jobs.special;

import ca.bradj.questown.core.init.TagsInit;
import net.minecraft.world.item.ItemStack;

/**
 * How much of a villager's hunger one item fills when eaten, as a share of
 * full.
 */
public final class FoodValues {
    static final float FULL_MEAL = 1f;
    static final float HALF_MEAL = 0.5f;
    static final float NOT_FOOD = 0f;

    private FoodValues() {
    }

    public static float fillOf(ItemStack item) {
        boolean isVillagerFood = item.is(TagsInit.Items.VILLAGER_FOOD);
        boolean isHalfMeal = item.is(TagsInit.Items.VILLAGER_HALF_MEALS);
        return fillOf(isVillagerFood, isHalfMeal);
    }

    /**
     * Items in #questown:villager_half_meals fill half; any other villager
     * food is a full meal.
     */
    static float fillOf(boolean isVillagerFood, boolean isHalfMeal) {
        if (isHalfMeal) {
            return HALF_MEAL;
        }
        return isVillagerFood ? FULL_MEAL : NOT_FOOD;
    }
}

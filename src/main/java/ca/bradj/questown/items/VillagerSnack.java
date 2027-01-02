package ca.bradj.questown.items;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;

/**
 * A cook's quick bite: one snack batch yields several, each a half meal for a
 * villager (see ExtractConversion.VILLAGER_SNACKS and
 * #questown:villager_half_meals).
 */
public class VillagerSnack extends Item {
    public static final String ITEM_ID = "villager_snack";

    private static final FoodProperties FOOD = new FoodProperties.Builder()
            .nutrition(2)
            .saturationMod(0.3f)
            .build();

    public VillagerSnack() {
        super(new Item.Properties().food(FOOD));
    }
}

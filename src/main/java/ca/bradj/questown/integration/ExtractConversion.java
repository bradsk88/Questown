package ca.bradj.questown.integration;

import ca.bradj.questown.core.init.items.ItemsInit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Predicate;

import java.util.function.Supplier;

/**
 * A product that {@link MarkExtractConversionSpecialRule} marks as pending on
 * insert, and that {@link TakeFromSlotSpecialRule} hands out as {@code count}
 * of another item when a villager takes it out.
 */
public record ExtractConversion(
        String id,
        Supplier<ItemStack> product,
        int count,
        Predicate<ItemStack> accepts
) {
    public static final ExtractConversion VILLAGER_SNACKS = new ExtractConversion(
            "villager_snacks",
            () -> new ItemStack(ItemsInit.VILLAGER_SNACK.get()),
            3,
            item -> item.is(Items.COOKED_BEEF) || item.is(Items.COOKED_MUTTON)
                    || item.is(Items.COOKED_PORKCHOP) || item.is(Items.COOKED_CHICKEN)
                    || item.is(Items.COOKED_RABBIT)
    );
}

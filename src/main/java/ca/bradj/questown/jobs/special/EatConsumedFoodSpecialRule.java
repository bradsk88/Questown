package ca.bradj.questown.jobs.special;

import ca.bradj.questown.integration.jobs.AfterCycleEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.jobs.QTNativeRule;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * At the end of a cycle, the villager eats each food item the cycle used up,
 * by that item's own fill value.
 */
public class EatConsumedFoodSpecialRule extends JobPhaseModifier implements QTNativeRule {

    /** The share of full hunger one item fills; 0 for anything not eaten. */
    @FunctionalInterface
    public interface FillOf {
        float of(ItemStack item);
    }

    private final FillOf fillOf;

    public EatConsumedFoodSpecialRule(FillOf fillOf) {
        this.fillOf = fillOf;
    }

    @Override
    public <CONTEXT> @Nullable CONTEXT afterCycleCompleted(
            CONTEXT ctxInput,
            AfterCycleEvent<CONTEXT> event
    ) {
        CONTEXT ctx = ctxInput;
        boolean ate = false;
        for (MCHeldItem item : event.consumedItems()) {
            float fill = fillOf.of(item.get().toMCItemStack());
            if (fill > FoodValues.NOT_FOOD) {
                ctx = event.hungerUpdater().apply(ctx, fill);
                ate = true;
            }
        }
        return ate ? ctx : null;
    }
}

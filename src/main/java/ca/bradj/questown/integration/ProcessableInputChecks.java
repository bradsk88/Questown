package ca.bradj.questown.integration;

import ca.bradj.questown.blocks.BreadOvenBake;
import ca.bradj.questown.integration.jobs.ItemCheck;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.world.FurnaceSlots;
import ca.bradj.questown.world.QTWorldAccess;

import java.util.Collection;
import java.util.function.Supplier;

/**
 * Narrows a job's item checks to items a processing block can work on in the
 * slot the job inserts into. A job's checks have no position, so this asks
 * whether a furnace or a {@link BreadOvenBake} would work on the item in its
 * input slot; the insert itself asks the block at the work spot.
 */
public class ProcessableInputChecks {

    private final int slotIndex;
    private final Supplier<QTWorldAccess> world;

    public ProcessableInputChecks(
            int slotIndex,
            Supplier<QTWorldAccess> world
    ) {
        this.slotIndex = slotIndex;
        this.world = world;
    }

    /** The ingredient check, refusing items no block can process there. */
    public ItemCheck<MCHeldItem> ingredients(ItemCheck<MCHeldItem> before) {
        return new ItemCheck<>() {
            @Override
            public boolean isEmpty(Collection<MCHeldItem> heldItems) {
                return before.isEmpty(heldItems);
            }

            @Override
            public boolean test(
                    Collection<MCHeldItem> heldItems,
                    MCHeldItem item
            ) {
                return before.test(heldItems, item)
                        && isProcessable(item.toItem());
            }

            @Override
            public String toString() {
                return before + " that slot " + slotIndex + " can process";
            }
        };
    }

    /**
     * The tool check, refusing a tool that is also the inserted ingredient
     * when no block can process it. Other tools are untouched.
     */
    public ItemCheck<MCTownItem> tools(
            ItemCheck<MCTownItem> before,
            ItemCheck<MCHeldItem> inserted
    ) {
        return new ItemCheck<>() {
            @Override
            public boolean isEmpty(Collection<MCHeldItem> heldItems) {
                return before.isEmpty(heldItems);
            }

            @Override
            public boolean test(
                    Collection<MCHeldItem> heldItems,
                    MCTownItem item
            ) {
                if (!before.test(heldItems, item)) {
                    return false;
                }
                MCHeldItem held = MCHeldItem.fromTown(item);
                return !inserted.test(heldItems, held) || isProcessable(item);
            }

            @Override
            public String toString() {
                return before.toString();
            }
        };
    }

    private boolean isProcessable(MCTownItem item) {
        boolean inputSlot = slotIndex == FurnaceSlots.INPUT
                || slotIndex == BreadOvenBake.SLOT_WHEAT;
        if (!inputSlot) {
            return true;
        }
        return BreadOvenBake.isWheat(item.toMCItemStack())
                || world.get().hasSmeltingRecipe(item.toMCItemStack());
    }
}

package ca.bradj.questown.integration;

import ca.bradj.questown.QT;
import ca.bradj.questown.integration.jobs.AfterInsertItemEvent;
import ca.bradj.questown.integration.jobs.BeforeInitEvent;
import ca.bradj.questown.integration.jobs.ItemCheck;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.mc.Util;
import ca.bradj.questown.world.QTWorldAccess;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import ca.bradj.questown.integration.jobs.QTNativeRule;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/**
 * Puts the state's ingredient into one slot of the job block. An item the
 * block can't work on in that slot is never this job's ingredient, nor a tool
 * that brings it, so a villager leaves it in storage.
 */
public class InsertIntoSlotSpecialRule extends JobPhaseModifier implements QTNativeRule {
    private final int slotIndex;

    public InsertIntoSlotSpecialRule(int i) {
        super();
        this.slotIndex = i;
    }

    @Override
    public void beforeInit(BeforeInitEvent bxEvent) {
        super.beforeInit(bxEvent);
        Supplier<QTWorldAccess> world = bxEvent.world();
        List<ItemCheck<MCHeldItem>> insertable = new ArrayList<>(1);
        bxEvent.replaceIngredients().replace(before -> {
            insertable.add(before);
            return onlyProcessableIngredients(before, world);
        });
        if (insertable.isEmpty()) {
            return;
        }
        bxEvent.replaceToolsOfEveryState().replace(
                before -> noUnprocessableInserts(
                        before, insertable.get(0), world
                )
        );
    }

    private ItemCheck<MCHeldItem> onlyProcessableIngredients(
            ItemCheck<MCHeldItem> before,
            Supplier<QTWorldAccess> world
    ) {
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
                        && canBeProcessed(world, item.toItem());
            }

            @Override
            public String toString() {
                return before + " that slot " + slotIndex + " can process";
            }
        };
    }

    private ItemCheck<MCTownItem> noUnprocessableInserts(
            ItemCheck<MCTownItem> before,
            ItemCheck<MCHeldItem> insertable,
            Supplier<QTWorldAccess> world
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
                return !insertable.test(heldItems, held)
                        || canBeProcessed(world, item);
            }

            @Override
            public String toString() {
                return before.toString();
            }
        };
    }

    private boolean canBeProcessed(
            Supplier<QTWorldAccess> world,
            MCTownItem item
    ) {
        return world.get().canBeProcessedInSlot(
                slotIndex, item.toMCItemStack()
        );
    }

    @Override
    public <CONTEXT> @Nullable CONTEXT afterInsertItem(
            CONTEXT ctxInput,
            AfterInsertItemEvent<CONTEXT> event
    ) {
        CONTEXT context = super.afterInsertItem(ctxInput, event);
        BlockPos pos = event.workSpot().workPosition();
        CONTEXT current = context == null ? ctxInput : context;
        if (!event.world().canBeProcessedInSlot(slotIndex, event.inserted())) {
            QT.BLOCK_LOGGER.warn(
                    "Slot {} at {} can't process {}; it goes back to the villager",
                    slotIndex,
                    Util.getTinyString(pos),
                    event.inserted()
            );
            return event.refuseInsert().apply(current);
        }
        if (event.world().insertIntoSlot(pos, slotIndex, event.inserted())) {
            return context;
        }
        if (event.world().getContainerSlotCount(pos) > 0) {
            QT.BLOCK_LOGGER.warn(
                    "Slot {} at {} is taken; {} goes back to the villager",
                    slotIndex,
                    Util.getTinyString(pos),
                    event.inserted()
            );
        } else {
            // Expected in warp, whose work spots have no containers.
            QT.BLOCK_LOGGER.debug(
                    "No container at {}; {} goes back to the villager",
                    Util.getTinyString(pos),
                    event.inserted()
            );
        }
        return event.refuseInsert().apply(current);
    }
}

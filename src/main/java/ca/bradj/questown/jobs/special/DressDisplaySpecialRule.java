package ca.bradj.questown.jobs.special;

import ca.bradj.questown.QT;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.jobs.QTNativeRule;
import ca.bradj.questown.integration.jobs.AfterInsertItemEvent;
import ca.bradj.questown.integration.jobs.BeforeChooseWorkSpotEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** Puts the inserted item on the display at the work spot, in the slot it fits. */
public class DressDisplaySpecialRule extends JobPhaseModifier implements QTNativeRule {

    @Override
    public <CONTEXT> @Nullable CONTEXT afterInsertItem(
            CONTEXT ctxInput,
            AfterInsertItemEvent<CONTEXT> event
    ) {
        CONTEXT ctxOut = super.afterInsertItem(ctxInput, event);
        BlockPos ws = event.workSpot().workPosition();
        ItemStack item = event.inserted();
        List<ItemStack> slots = event.world().getDisplaySlots(ws);
        int slot = DisplayFit.slotFor(slots, item);
        if (slot == DisplayFit.NO_SLOT || !event.world().setDisplaySlot(ws, slot, ca.bradj.questown.mc.Compat.copyWithCount(item, 1))) {
            // The villager no longer has the item: drop it rather than lose it.
            event.world().dropItem(ws, ca.bradj.questown.mc.Compat.copyWithCount(item, 1));
            QT.JOB_LOGGER.error("No free display slot for {} @ {} (slots {}): dropped it there", item, ws, slots);
            return ctxOut;
        }
        QT.JOB_LOGGER.info("Displayed {} on the display at {} (slot {})", item, ws, slot);
        return ctxOut;
    }

    /** The fullest display first, so one display is finished before the next is started. */
    @Override
    public void beforeChooseWorkSpot(BeforeChooseWorkSpotEvent event) {
        super.beforeChooseWorkSpot(event);
        Comparator<BlockPos> byFilledSlots = Comparator.comparingLong(
                p -> event.world().getDisplaySlots(p).stream().filter(i -> !i.isEmpty()).count());
        event.sortBy().accept(byFilledSlots.reversed());
    }
}

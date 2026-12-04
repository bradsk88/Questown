package ca.bradj.questown.integration;

import ca.bradj.questown.QT;
import ca.bradj.questown.integration.jobs.AfterInsertItemEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.mc.Util;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import ca.bradj.questown.integration.jobs.QTNativeRule;

public class InsertIntoSlotSpecialRule extends JobPhaseModifier implements QTNativeRule {
    private final int slotIndex;

    public InsertIntoSlotSpecialRule(int i) {
        super();
        this.slotIndex = i;
    }

    @Override
    public <CONTEXT> @Nullable CONTEXT afterInsertItem(
            CONTEXT ctxInput,
            AfterInsertItemEvent<CONTEXT> event
    ) {
        CONTEXT context = super.afterInsertItem(ctxInput, event);
        BlockPos pos = event.workSpot().workPosition();
        if (event.world().insertIntoSlot(pos, slotIndex, event.inserted())) {
            return context;
        }
        // No container (a warp work spot) or the slot is taken: the villager keeps the item.
        QT.BLOCK_LOGGER.warn(
                "{}: Could not put {} in slot {} at {}; the villager keeps it.",
                getClass().getSimpleName(),
                event.inserted(),
                slotIndex,
                Util.getTinyString(pos)
        );
        return event.returnInserted().apply(context == null ? ctxInput : context);
    }
}

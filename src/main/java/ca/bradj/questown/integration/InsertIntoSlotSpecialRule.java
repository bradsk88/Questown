package ca.bradj.questown.integration;

import ca.bradj.questown.QT;
import ca.bradj.questown.integration.jobs.AfterInsertItemEvent;
import ca.bradj.questown.integration.jobs.BeforeInitEvent;
import ca.bradj.questown.integration.jobs.ItemCheck;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.mc.Util;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import ca.bradj.questown.integration.jobs.QTNativeRule;

/**
 * Puts the state's ingredient into one slot of the job block. An item the
 * slot can't process fails this state's ingredient check and every state's
 * tool check, so a villager leaves it in storage instead of locking the
 * block.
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
        @Nullable ItemCheck<MCHeldItem> inserted =
                bxEvent.replaceIngredients().current();
        if (inserted == null) {
            return;
        }
        ProcessableInputChecks checks =
                new ProcessableInputChecks(slotIndex, bxEvent.world());
        bxEvent.replaceIngredients().replace(checks::ingredients);
        bxEvent.replaceToolsOfEveryState().replace(
                before -> checks.tools(before, inserted)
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
        if (!event.world().canProcessInSlot(pos, slotIndex, event.inserted())) {
            return refuseUnprocessable(event, pos, current);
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

    private <CONTEXT> CONTEXT refuseUnprocessable(
            AfterInsertItemEvent<CONTEXT> event,
            BlockPos pos,
            CONTEXT current
    ) {
        QT.BLOCK_LOGGER.warn(
                "Slot {} at {} can't process {}, though the job's item checks"
                        + " should have left it in storage; it goes back"
                        + " to the villager",
                slotIndex,
                Util.getTinyString(pos),
                event.inserted()
        );
        return event.refuseInsert().apply(current);
    }
}

package ca.bradj.questown.jobs.special;

import ca.bradj.questown.QT;
import ca.bradj.questown.integration.jobs.AfterInsertItemEvent;
import ca.bradj.questown.integration.jobs.BeforeInitEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.jobs.QTNativeRule;
import ca.bradj.questown.mc.Util;
import ca.bradj.questown.world.QTWorldAccess;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Puts the inserted item into the job block's container. A container with
 * no free slot (full, or one with no item storage, such as an ender chest)
 * is not a job block, so the job looks elsewhere instead of retrying it. An
 * insert that still fails is refused: the villager keeps the item.
 */
public class AddItemToContainerSpecialRule extends
        JobPhaseModifier implements QTNativeRule {

    public AddItemToContainerSpecialRule() {

    }

    @Override
    public void beforeInit(BeforeInitEvent bxEvent) {
        super.beforeInit(bxEvent);
        bxEvent.jobBlockCheckReplacer().accept(before -> ctx ->
                before.test(ctx)
                        && hasFreeSlot(bxEvent.world().get(), ctx.blockPos())
        );
    }

    @Override
    public <CONTEXT> @Nullable CONTEXT afterInsertItem(
            CONTEXT ctxInput,
            AfterInsertItemEvent<CONTEXT> event
    ) {
        CONTEXT ctxOut = super.afterInsertItem(ctxInput, event);
        BlockPos ws = event.workSpot().workPosition();
        if (event.world().insertIntoContainer(ws, event.inserted())) {
            return ctxOut;
        }
        QT.JOB_LOGGER.warn(
                "Container at {} filled after it was chosen; {} goes back"
                        + " to the villager",
                Util.getTinyString(ws),
                event.inserted()
        );
        CONTEXT current = ctxOut == null ? ctxInput : ctxOut;
        return event.refuseInsert().apply(current);
    }

    private static boolean hasFreeSlot(
            QTWorldAccess world,
            BlockPos pos
    ) {
        int slots = world.getContainerSlotCount(pos);
        for (int i = 0; i < slots; i++) {
            if (world.getContainerSlot(pos, i).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}

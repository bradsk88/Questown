package ca.bradj.questown.integration;

import ca.bradj.questown.InventoryFullStrategy;
import ca.bradj.questown.QT;
import ca.bradj.questown.integration.jobs.BeforeExtractEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.mc.Util;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import ca.bradj.questown.integration.jobs.QTNativeRule;

public class TakeFromSlotSpecialRule extends JobPhaseModifier implements QTNativeRule {
    private final int slotIndex;
    private final @Nullable ExtractConversion conversion;

    public TakeFromSlotSpecialRule(int i) {
        this(i, null);
    }

    public TakeFromSlotSpecialRule(
            int i,
            @Nullable ExtractConversion conversion
    ) {
        super();
        this.slotIndex = i;
        this.conversion = conversion;
    }

    @Override
    public <CONTEXT> @Nullable CONTEXT beforeExtract(
            CONTEXT ctxInput,
            BeforeExtractEvent<CONTEXT> event
    ) {
        CONTEXT ctxBefore = super.beforeExtract(ctxInput, event);
        if (ctxBefore == null) {
            ctxBefore = ctxInput;
        }
        ItemStack output = event.world().getContainerSlot(event.workSpot(), slotIndex);
        boolean marked = !output.isEmpty() && spendPendingConversion(event);
        boolean convert = marked && conversion.accepts().test(output);
        if (convert && !event.entity().canAccept(ctxBefore, conversion.count())) {
            event.world().addPendingConversion(event.workSpot(), conversion.id());
            return ctxBefore;
        }
        ItemStack extracted = event.world().extractFromSlot(event.workSpot(), slotIndex, 1);
        if (extracted.isEmpty()) {
            if (marked) {
                event.world().addPendingConversion(event.workSpot(), conversion.id());
            }
            QT.BLOCK_LOGGER.error(
                    "{}: No container or empty slot at {}, cannot apply special rule.",
                    getClass(),
                    Util.getTinyString(event.workSpot())
            );
            return ctxBefore;
        }
        if (!convert) {
            MCHeldItem item = MCHeldItem.fromTown(extracted);
            return event.entity().tryGiveItem(
                    ctxBefore,
                    item,
                    InventoryFullStrategy.DROP_ON_GROUND
            );
        }
        return giveConverted(ctxBefore, event, extracted, conversion);
    }

    private boolean spendPendingConversion(BeforeExtractEvent<?> event) {
        if (conversion == null) {
            return false;
        }
        return event.world().trySpendPendingConversion(
                event.workSpot(),
                conversion.id()
        );
    }

    /**
     * Each converted item goes to the villager on its own, so each takes its
     * own slot.
     */
    private static <CONTEXT> CONTEXT giveConverted(
            CONTEXT ctx,
            BeforeExtractEvent<CONTEXT> event,
            ItemStack extracted,
            ExtractConversion conversion
    ) {
        QT.JOB_LOGGER.info(
                "[extract-conversion] {} at {} became {}x {}",
                extracted.getItem(),
                Util.getTinyString(event.workSpot()),
                conversion.count(),
                conversion.id()
        );
        CONTEXT out = ctx;
        for (int i = 0; i < conversion.count(); i++) {
            MCHeldItem unit = MCHeldItem.fromTown(conversion.product().get());
            CONTEXT given = event.entity().tryGiveItem(
                    out,
                    unit,
                    InventoryFullStrategy.DROP_ON_GROUND
            );
            if (given != null) {
                out = given;
            }
        }
        return out;
    }
}

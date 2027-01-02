package ca.bradj.questown.integration;

import ca.bradj.questown.integration.jobs.AfterInsertItemEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.jobs.QTNativeRule;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Each insert makes the work block owe one more product in the conversion's
 * form.
 */
public class MarkExtractConversionSpecialRule extends JobPhaseModifier implements QTNativeRule {
    private final ExtractConversion conversion;

    public MarkExtractConversionSpecialRule(ExtractConversion conversion) {
        this.conversion = conversion;
    }

    @Override
    public <CONTEXT> @Nullable CONTEXT afterInsertItem(
            CONTEXT ctxInput,
            AfterInsertItemEvent<CONTEXT> event
    ) {
        BlockPos pos = event.workSpot().workPosition();
        event.world().addPendingConversion(pos, conversion.id());
        return null;
    }
}

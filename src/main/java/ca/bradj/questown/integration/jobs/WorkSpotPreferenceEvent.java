package ca.bradj.questown.integration.jobs;

import ca.bradj.questown.world.QTWorldAccess;
import net.minecraft.core.BlockPos;

/** Asks a rule how much it prefers working at {@code jobBlock}. */
public record WorkSpotPreferenceEvent(
        QTWorldAccess world,
        BlockPos jobBlock
) {
}

package ca.bradj.questown.integration.jobs;

import ca.bradj.questown.world.QTWorldAccess;
import net.minecraft.core.BlockPos;

import java.util.Comparator;
import java.util.function.Consumer;

/**
 * Fires before a villager chooses which job block to work at. A rule that cares which block comes first passes
 * {@code sortBy} an order: job blocks it sorts first are tried first.
 */
public record BeforeChooseWorkSpotEvent(
        QTWorldAccess world,
        Consumer<Comparator<BlockPos>> sortBy
) {
}

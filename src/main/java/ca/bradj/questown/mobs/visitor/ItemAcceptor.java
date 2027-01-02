package ca.bradj.questown.mobs.visitor;

import ca.bradj.questown.InventoryFullStrategy;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import org.jetbrains.annotations.Nullable;

public interface ItemAcceptor<TOWN> {
    /** Realtime can drop overflow. During a warp the entire batch needs room. */
    default boolean canAccept(TOWN town, int count) {
        return true;
    }

    @Nullable TOWN tryGiveItem(
            TOWN town,
            MCHeldItem item,
            InventoryFullStrategy inventoryFullStrategy
    );
}

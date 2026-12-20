package ca.bradj.questown.jobs.gatherer;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import net.minecraft.resources.ResourceLocation;

/** Where a trip's loot comes from: the job's loot table prefix and the biome it draws from. */
public record LootTrip(GathererTools.LootTablePrefix prefix, ResourceLocation biome) {

    /** {@code item}, stamped as found on this trip, so the town's knowledge learns it like the rest of the loot. */
    public MCHeldItem stamp(MCTownItem item) {
        return MCHeldItem.fromLootTable(item, prefix, biome);
    }
}

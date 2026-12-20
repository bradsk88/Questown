package ca.bradj.questown.integration.jobs;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.jobs.gatherer.LootTrip;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import com.google.common.collect.ImmutableList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Fires after a job generates the items it produced, before the villager takes them. {@code results} is the
 * current set; pass {@code replaceResults} a new one to change it. {@code reroll} generates a fresh set.
 * {@code trip} is the loot table and biome the results came from, or null when they aren't loot.
 */
public record AfterGenerateResultsEvent(
        @Nullable TownFlagBlockEntity flag,
        ServerLevel level,
        ImmutableList<MCHeldItem> results,
        @Nullable LootTrip trip,
        Supplier<Iterable<MCHeldItem>> reroll,
        Consumer<Iterable<MCHeldItem>> replaceResults
) {

    /** {@code stack} as found on this trip, so the town's knowledge learns it; unstamped when there is no trip. */
    public MCHeldItem tripLoot(ItemStack stack) {
        MCTownItem item = MCTownItem.fromMCItemStack(stack);
        if (trip == null) {
            return MCHeldItem.fromTown(item);
        }
        return trip.stamp(item);
    }
}

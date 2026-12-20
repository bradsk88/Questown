package ca.bradj.questown.integration.jobs;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.jobs.gatherer.GathererTools;
import ca.bradj.questown.jobs.gatherer.LootTrip;
import ca.bradj.questown.jobs.gatherer.Loots;
import com.google.common.collect.ImmutableList;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

/** An item a rule adds to a trip's loot carries the trip's table and biome, so the town's knowledge learns it. */
class AfterGenerateResultsEventTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static AfterGenerateResultsEvent event(LootTrip trip) {
        return new AfterGenerateResultsEvent(null, null, ImmutableList.of(), trip, ImmutableList::of, r -> {});
    }

    @Test
    void tripLoot_takesTheTripsTableAndBiome() {
        LootTrip trip = new LootTrip(new GathererTools.LootTablePrefix("jobs/hunter_sword"), new ResourceLocation("minecraft", "savanna"));

        MCHeldItem mutton = event(trip).tripLoot(new ItemStack(Items.MUTTON));

        Assertions.assertEquals(Items.MUTTON, mutton.get().get());
        Assertions.assertEquals("jobs/hunter_sword", mutton.acquiredViaLootTablePrefix());
        Assertions.assertEquals("minecraft:savanna", mutton.foundInBiome());
    }

    @Test
    void tripLoot_withNoTrip_isUnstamped() {
        MCHeldItem mutton = event(null).tripLoot(new ItemStack(Items.MUTTON));

        Assertions.assertEquals(Items.MUTTON, mutton.get().get());
        Assertions.assertNull(mutton.acquiredViaLootTablePrefix());
        Assertions.assertNull(mutton.foundInBiome());
    }

    @Test
    void anUnmappedTrip_drawsFromTheFallbackBiome() {
        LootTrip trip = Loots.trip(new GathererTools.LootTablePrefix("jobs/hunter_sword"), List.of());

        Assertions.assertEquals(Loots.fallbackBiome, trip.biome());
    }
}

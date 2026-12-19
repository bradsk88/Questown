package ca.bradj.questown.jobs.special;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.jobs.gatherer.GathererTools;
import ca.bradj.questown.jobs.gatherer.Loots;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

/** The first hunt's mutton carries a loot table and biome, so the town's knowledge learns it. */
class FirstHunterRawFoodRuleTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theMutton_takesTheTripsTableAndBiome() {
        MCHeldItem leather = MCHeldItem.fromLootTable(
                MCTownItem.fromMCItemStack(new ItemStack(Items.LEATHER)),
                new GathererTools.LootTablePrefix("jobs/hunter_sword"),
                new ResourceLocation("minecraft", "savanna")
        );

        MCHeldItem mutton = FirstHunterRawFoodRule.guaranteedFood(List.of(MCHeldItem.fromMCItemStack(new ItemStack(Items.STICK)), leather));

        Assertions.assertEquals(Items.MUTTON, mutton.get().get());
        Assertions.assertEquals("jobs/hunter_sword", mutton.acquiredViaLootTablePrefix());
        Assertions.assertEquals("minecraft:savanna", mutton.foundInBiome());
    }

    @Test
    void aTripWithNoTaggedLoot_usesTheHunterTableInTheFallbackBiome() {
        MCHeldItem mutton = FirstHunterRawFoodRule.guaranteedFood(List.of());

        Assertions.assertEquals(FirstHunterRawFoodRule.HUNTER_PREFIX.value(), mutton.acquiredViaLootTablePrefix());
        Assertions.assertEquals(Loots.fallbackBiome.toString(), mutton.foundInBiome());
    }
}

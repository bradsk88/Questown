package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.integration.jobs.AfterGenerateResultsEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.jobs.gatherer.GathererTools;
import ca.bradj.questown.jobs.gatherer.LootTrip;
import ca.bradj.questown.jobs.special.FirstHunterRawFoodRule;
import ca.bradj.questown.jobs.special.PreferRequestedLootRule;
import com.google.common.collect.ImmutableList;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

class PostGenerateResultsHookTest {

    private static class Append extends JobPhaseModifier {
        private final ItemStack item;

        Append(ItemStack item) {
            this.item = item;
        }

        @Override
        public void afterGenerateResults(AfterGenerateResultsEvent event) {
            List<MCHeldItem> out = new ArrayList<>(event.results());
            out.add(MCHeldItem.fromMCItemStack(item));
            event.replaceResults().accept(out);
        }
    }

    private static class AppendTripLoot extends JobPhaseModifier {
        @Override
        public void afterGenerateResults(AfterGenerateResultsEvent event) {
            List<MCHeldItem> out = new ArrayList<>(event.results());
            out.add(event.tripLoot(new ItemStack(Items.BONE)));
            event.replaceResults().accept(out);
        }
    }

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        SpecialRulesRegistry.resetForTesting();
        SpecialRulesRegistry.registerSpecialRule(new ResourceLocation("questown", "append_bone"), new Append(new ItemStack(Items.BONE)));
        SpecialRulesRegistry.registerSpecialRule(new ResourceLocation("questown", "append_stick"), new Append(new ItemStack(Items.STICK)));
        SpecialRulesRegistry.registerSpecialRule(new ResourceLocation("questown", "first_hunter_raw_food_test"), new FirstHunterRawFoodRule());
        SpecialRulesRegistry.registerSpecialRule(new ResourceLocation("questown", "append_trip_loot"), new AppendTripLoot());
        SpecialRulesRegistry.finalizeForServer();
    }

    private static ImmutableList<MCHeldItem> rolled() {
        return ImmutableList.of(MCHeldItem.fromMCItemStack(new ItemStack(Items.LEATHER)));
    }

    private static List<Item> items(Iterable<MCHeldItem> results) {
        List<Item> out = new ArrayList<>();
        results.forEach(i -> out.add(i.get().toMCItemStack().getItem()));
        return out;
    }

    @Test
    void rulesRunInTheOrderTheJobListsThem() {
        Iterable<MCHeldItem> out = PostGenerateResultsHook.run(
                List.of("append_stick", "append_bone"), null, null, rolled(), null, PostGenerateResultsHookTest::rolled);
        Assertions.assertEquals(List.of(Items.LEATHER, Items.STICK, Items.BONE), items(out));
    }

    @Test
    void aRuleAddingTripLoot_stampsItWithTheTripTheHookWasGiven() {
        LootTrip trip = new LootTrip(new GathererTools.LootTablePrefix("jobs/hunter_sword"), new ResourceLocation("minecraft", "savanna"));
        List<MCHeldItem> out = new ArrayList<>();
        PostGenerateResultsHook.run(
                List.of("append_trip_loot"), null, null, rolled(), trip, PostGenerateResultsHookTest::rolled).forEach(out::add);
        MCHeldItem bone = out.get(1);
        Assertions.assertEquals(Items.BONE, bone.get().get());
        Assertions.assertEquals("jobs/hunter_sword", bone.acquiredViaLootTablePrefix());
        Assertions.assertEquals("minecraft:savanna", bone.foundInBiome());
    }

    @Test
    void aRuleThatReplacesNothing_keepsTheRoll() {
        ImmutableList<MCHeldItem> roll = rolled();
        Assertions.assertSame(roll, PostGenerateResultsHook.run(
                List.of("first_hunter_raw_food_test"), null, null, roll, null, PostGenerateResultsHookTest::rolled));
    }

    @Test
    void noRules_returnsTheRoll() {
        ImmutableList<MCHeldItem> roll = rolled();
        Assertions.assertSame(roll, PostGenerateResultsHook.run(List.of(), null, null, roll, null, PostGenerateResultsHookTest::rolled));
    }

    @Test
    void firstHunterRawFood_withoutAFlag_addsNothing() {
        List<Iterable<MCHeldItem>> replaced = new ArrayList<>();
        new FirstHunterRawFoodRule().afterGenerateResults(new AfterGenerateResultsEvent(
                null, null, rolled(), null, PostGenerateResultsHookTest::rolled, replaced::add));
        Assertions.assertEquals(List.of(), replaced);
    }

    @Test
    void preferRequestedLoot_withoutAFlag_keepsTheRoll() {
        List<Iterable<MCHeldItem>> replaced = new ArrayList<>();
        new PreferRequestedLootRule().afterGenerateResults(new AfterGenerateResultsEvent(
                null, null, rolled(), null, PostGenerateResultsHookTest::rolled, replaced::add));
        Assertions.assertEquals(List.of(), replaced);
    }
}

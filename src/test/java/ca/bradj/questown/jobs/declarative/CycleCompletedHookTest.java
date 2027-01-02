package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.jobs.SpecialRules;
import ca.bradj.questown.jobs.special.EatConsumedFoodSpecialRule;
import com.google.common.collect.ImmutableList;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

class CycleCompletedHookTest {

    private static final float BREAD_FILL = 0.5f;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        SpecialRulesRegistry.resetForTesting();
        SpecialRulesRegistry.registerSpecialRule(
                new ResourceLocation("questown", SpecialRules.EAT_CONSUMED_FOOD),
                new EatConsumedFoodSpecialRule(
                        stack -> stack.is(Items.BREAD) ? BREAD_FILL : 0f
                )
        );
        SpecialRulesRegistry.finalizeForServer();
    }

    @Test
    void eatRule_feedsTheVillagerOncePerConsumedFood_notOncePerCycle() {
        List<Float> eaten = new ArrayList<>();

        Boolean out = runHook(
                List.of(SpecialRules.EAT_CONSUMED_FOOD),
                eaten,
                MCHeldItem.fromTown(Items.BREAD),
                MCHeldItem.fromTown(Items.BREAD)
        );

        Assertions.assertEquals(List.of(BREAD_FILL, BREAD_FILL), eaten);
        Assertions.assertEquals(Boolean.TRUE, out);
    }

    @Test
    void eatRule_withNothingEdibleConsumed_returnsNull_soTheCallerKeepsItsTown() {
        List<Float> eaten = new ArrayList<>();

        Boolean out = runHook(
                List.of(SpecialRules.EAT_CONSUMED_FOOD),
                eaten,
                MCHeldItem.fromTown(Items.STONE_SWORD)
        );

        Assertions.assertNull(out);
        Assertions.assertTrue(eaten.isEmpty());
    }

    @Test
    void jobWithoutTheEatRule_eatsNothing_evenWhenItUsedUpFood() {
        List<Float> eaten = new ArrayList<>();

        Boolean out = runHook(
                List.of(SpecialRules.APPLY_COMFORTABLE_EATING),
                eaten,
                MCHeldItem.fromTown(Items.BREAD)
        );

        Assertions.assertNull(out);
        Assertions.assertTrue(eaten.isEmpty());
    }

    private static Boolean runHook(
            List<String> rules,
            List<Float> eaten,
            MCHeldItem... consumed
    ) {
        return CycleCompletedHook.run(
                true,
                rules,
                ImmutableList.copyOf(consumed),
                (town, fill) -> {
                    eaten.add(fill);
                    return town;
                }
        );
    }
}

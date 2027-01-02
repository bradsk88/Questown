package ca.bradj.questown.integration;

import ca.bradj.questown.jobs.declarative.PostInsertHook;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import ca.bradj.questown.jobs.WorkedSpot;
import ca.bradj.questown.world.TestWorldAccess;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.UUID;

class MarkExtractConversionSpecialRuleTest {

    private static final BlockPos FURNACE = new BlockPos(10, 64, 10);
    private static final BlockPos OTHER_FURNACE = new BlockPos(12, 64, 10);
    private static final String SNACKS = ExtractConversion.VILLAGER_SNACKS.id();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        SpecialRulesRegistry.resetForTesting();
        SpecialRulesRegistry.registerSpecialRule(
                new ResourceLocation("questown", "insert_into_slot_0"), new InsertIntoSlotSpecialRule(0));
        SpecialRulesRegistry.registerSpecialRule(
                new ResourceLocation("questown", "mark_snack_batch"),
                new MarkExtractConversionSpecialRule(ExtractConversion.VILLAGER_SNACKS));
        SpecialRulesRegistry.finalizeForServer();
    }

    @Test
    void oneInsert_leavesOneSnackLoadPending_soTheNextExtractionConverts() {
        TestWorldAccess world = new TestWorldAccess().withContainer(FURNACE, 3);

        insertRawMeat(world, FURNACE);

        Assertions.assertEquals(1, world.getPendingConversions(FURNACE, SNACKS));
    }

    @Test
    void twoBatchesAwaitExtractionAfterTheFirstMeatFinishesCooking() {
        TestWorldAccess world = new TestWorldAccess().withContainer(FURNACE, 3);

        insertRawMeat(world, FURNACE);
        world.extractFromSlot(FURNACE, 0, 1);
        insertRawMeat(world, FURNACE);

        Assertions.assertEquals(2, world.getPendingConversions(FURNACE, SNACKS));
    }

    @Test
    void insertIntoOneFurnace_leavesOtherFurnacesUnmarked_soTheyGiveCookedMeals() {
        TestWorldAccess world = new TestWorldAccess().withContainer(FURNACE, 3);

        insertRawMeat(world, FURNACE);

        Assertions.assertEquals(
                0,
                world.getPendingConversions(OTHER_FURNACE, SNACKS)
        );
    }

    @Test
    void occupiedInputRefusesMeatWithoutConvertingTheNextMeal() {
        TestWorldAccess world = new TestWorldAccess().withContainer(FURNACE, 3)
                .withContainerSlot(FURNACE, 0, new ItemStack(Items.POTATO));

        Assertions.assertEquals(false, insertRawMeat(world, FURNACE));
        Assertions.assertEquals(0, world.getPendingConversions(FURNACE, SNACKS));
    }

    private static Boolean insertRawMeat(TestWorldAccess world, BlockPos furnace) {
        return PostInsertHook.run(true, List.of("insert_into_slot_0", "mark_snack_batch"),
                world, new WorkedSpot<>(furnace, 1), new ItemStack(Items.BEEF),
                town -> town, town -> false, UUID.randomUUID());
    }
}

package ca.bradj.questown.integration;

import ca.bradj.questown.InventoryFullStrategy;
import ca.bradj.questown.integration.jobs.BeforeExtractEvent;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.mobs.visitor.ItemAcceptor;
import ca.bradj.questown.world.TestWorldAccess;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

class TakeFromSlotSpecialRuleTest {

    private static final BlockPos FURNACE = new BlockPos(10, 64, 10);
    private static final int OUTPUT_SLOT = 2;
    // Unit tests register no mod items, so bread stands in for the villager snack.
    private static final ExtractConversion SNACKS = new ExtractConversion(
            ExtractConversion.VILLAGER_SNACKS.id(),
            () -> new ItemStack(Items.BREAD),
            ExtractConversion.VILLAGER_SNACKS.count(),
            ExtractConversion.VILLAGER_SNACKS.accepts()
    );

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void cookExtract_afterASnackLoad_givesThreeSnacks_eachInItsOwnSlot() {
        TestWorldAccess world = furnaceWith(Items.COOKED_BEEF, 1);
        world.addPendingConversion(FURNACE, SNACKS.id());
        Cook cook = new Cook();

        extract(world, cook);

        Assertions.assertEquals(
                List.of(Items.BREAD, Items.BREAD, Items.BREAD),
                cook.itemsReceived()
        );
        Assertions.assertEquals(
                List.of(1, 1, 1),
                cook.quantitiesPerGift(),
                "no stacking: each snack is its own item"
        );
        Assertions.assertTrue(
                world.getSlotContents(FURNACE, OUTPUT_SLOT).isEmpty(),
                "the cooked meat was used up"
        );
        Assertions.assertEquals(
                0,
                world.getPendingConversions(FURNACE, SNACKS.id())
        );
    }

    @Test
    void cookExtract_withNoSnackLoad_givesTheCookedMeal_asBefore() {
        TestWorldAccess world = furnaceWith(Items.COOKED_BEEF, 1);
        Cook cook = new Cook();

        extract(world, cook);

        Assertions.assertEquals(List.of(Items.COOKED_BEEF), cook.itemsReceived());
    }

    @Test
    void twoSnackLoadsStackedInTheOutput_eachExtractionSpendsOneLoad() {
        TestWorldAccess world = furnaceWith(Items.COOKED_BEEF, 2);
        world.addPendingConversion(FURNACE, SNACKS.id());
        world.addPendingConversion(FURNACE, SNACKS.id());
        Cook cook = new Cook();

        extract(world, cook);
        int pendingAfterFirst = world.getPendingConversions(FURNACE, SNACKS.id());
        extract(world, cook);

        Assertions.assertEquals(1, pendingAfterFirst);
        Assertions.assertEquals(6, cook.itemsReceived().size());
    }

    @Test
    void emptyOutputSlot_keepsTheSnackLoadPending_untilTheMeatIsCooked() {
        TestWorldAccess world = new TestWorldAccess().withContainer(FURNACE, 3);
        world.addPendingConversion(FURNACE, SNACKS.id());
        Cook cook = new Cook();

        extract(world, cook);

        Assertions.assertTrue(cook.itemsReceived().isEmpty());
        Assertions.assertEquals(
                1,
                world.getPendingConversions(FURNACE, SNACKS.id())
        );
    }

    @Test
    void replacedMeatCannotTurnAPotatoIntoSnacks() {
        TestWorldAccess world = furnaceWith(Items.BAKED_POTATO, 1);
        world.addPendingConversion(FURNACE, SNACKS.id());
        Cook cook = new Cook();

        extract(world, cook);

        Assertions.assertEquals(List.of(Items.BAKED_POTATO), cook.itemsReceived());
        Assertions.assertEquals(0, world.getPendingConversions(FURNACE, SNACKS.id()));
    }

    @Test
    void insufficientRoomLeavesTheWholeBatchForTheNextExtraction() {
        TestWorldAccess world = furnaceWith(Items.COOKED_BEEF, 1);
        world.addPendingConversion(FURNACE, SNACKS.id());
        Cook cook = new Cook() {
            @Override
            public boolean canAccept(Boolean town, int count) {
                return count <= 2;
            }
        };

        extract(world, cook);

        Assertions.assertTrue(cook.itemsReceived().isEmpty());
        Assertions.assertEquals(1, world.getPendingConversions(FURNACE, SNACKS.id()));
        Assertions.assertTrue(world.getSlotContents(FURNACE, OUTPUT_SLOT).is(Items.COOKED_BEEF));
    }

    private static TestWorldAccess furnaceWith(Item cooked, int count) {
        return new TestWorldAccess()
                .withContainer(FURNACE, 3)
                .withContainerSlot(FURNACE, OUTPUT_SLOT, new ItemStack(cooked, count));
    }

    private static void extract(TestWorldAccess world, Cook cook) {
        BeforeExtractEvent<Boolean> event = new BeforeExtractEvent<>(
                world,
                cook,
                FURNACE,
                Items.BEEF,
                () -> {},
                () -> Collections.singletonList(FURNACE)
        );
        new TakeFromSlotSpecialRule(OUTPUT_SLOT, SNACKS).beforeExtract(true, event);
    }

    private static class Cook implements ItemAcceptor<Boolean> {
        private final List<MCHeldItem> received = new ArrayList<>();

        @Override
        public @Nullable Boolean tryGiveItem(
                Boolean town,
                MCHeldItem item,
                InventoryFullStrategy strategy
        ) {
            received.add(item);
            return town;
        }

        List<Item> itemsReceived() {
            return received.stream()
                           .map(i -> i.get().toMCItemStack().getItem())
                           .toList();
        }

        List<Integer> quantitiesPerGift() {
            return received.stream().map(i -> i.get().quantity()).toList();
        }
    }
}

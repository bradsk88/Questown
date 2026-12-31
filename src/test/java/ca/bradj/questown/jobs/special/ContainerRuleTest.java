package ca.bradj.questown.jobs.special;

import ca.bradj.questown.InventoryFullStrategy;
import ca.bradj.questown.integration.InsertIntoSlotSpecialRule;
import ca.bradj.questown.integration.TakeFromSlotSpecialRule;
import ca.bradj.questown.integration.jobs.*;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.jobs.JobBlockTestContext;
import ca.bradj.questown.jobs.WorkedSpot;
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
import java.util.function.Predicate;

class ContainerRuleTest {

    private static final BlockPos WORK_SPOT = new BlockPos(10, 64, 10);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static class TestItemAcceptor implements ItemAcceptor<Boolean> {
        final List<MCHeldItem> givenItems = new ArrayList<>();

        @Override
        public @Nullable Boolean tryGiveItem(
                Boolean town,
                MCHeldItem item,
                InventoryFullStrategy inventoryFullStrategy
        ) {
            givenItems.add(item);
            return town;
        }
    }

    // ========== InsertIntoSlotSpecialRule ==========

    @Test
    void insertIntoSlot_shouldPlaceItemInCorrectSlot() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 3);

        ItemStack coal = new ItemStack(Items.COAL, 1);
        AfterInsertItemEvent<Boolean> event = new AfterInsertItemEvent<>(
                world,
                coal,
                new WorkedSpot<>(WORK_SPOT, 0),
                town -> town,
                town -> town,
                java.util.UUID.randomUUID()
        );

        InsertIntoSlotSpecialRule rule = new InsertIntoSlotSpecialRule(1);
        rule.afterInsertItem(true, event);

        Assertions.assertTrue(
                ItemStack.matches(coal, world.getSlotContents(WORK_SPOT, 1)),
                "Item should be in slot 1"
        );
        Assertions.assertTrue(
                world.getSlotContents(WORK_SPOT, 0).isEmpty(),
                "Slot 0 should remain empty"
        );
    }

    @Test
    void insertIntoSlot_refusesTheInsert_whenNotAContainer() {
        TestWorldAccess world = new TestWorldAccess(); // no container

        Assertions.assertEquals(1, refusalsAfterInsert(world, 0));
    }

    @Test
    void insertIntoSlot_refusesTheInsert_whenTheSlotIsTaken() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 3)
                .withContainerSlot(WORK_SPOT, 1, new ItemStack(Items.COAL, 1));

        Assertions.assertEquals(1, refusalsAfterInsert(world, 1));
    }

    @Test
    void insertIntoSlot_putsTheItemInTheSlot_whenItFits() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 3);

        Assertions.assertEquals(0, refusalsAfterInsert(world, 1));
        Assertions.assertEquals(Items.COAL, world.getSlotContents(WORK_SPOT, 1).getItem());
    }

    private static int refusalsAfterInsert(TestWorldAccess world, int slot) {
        int[] refusals = {0};
        AfterInsertItemEvent<Boolean> event = new AfterInsertItemEvent<>(
                world,
                new ItemStack(Items.COAL, 1),
                new WorkedSpot<>(WORK_SPOT, 0),
                town -> town,
                town -> {
                    refusals[0]++;
                    return town;
                },
                java.util.UUID.randomUUID()
        );
        new InsertIntoSlotSpecialRule(slot).afterInsertItem(true, event);
        return refusals[0];
    }

    // ========== TakeFromSlotSpecialRule ==========

    @Test
    void takeFromSlot_shouldExtractItemAndGiveToEntity() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 3)
                .withContainerSlot(WORK_SPOT, 1, new ItemStack(Items.IRON_INGOT, 5));

        TestItemAcceptor entity = new TestItemAcceptor();
        BeforeExtractEvent<Boolean> event = new BeforeExtractEvent<>(
                world,
                entity,
                WORK_SPOT,
                Items.IRON_INGOT,
                () -> {},
                () -> Collections.singletonList(WORK_SPOT)
        );

        TakeFromSlotSpecialRule rule = new TakeFromSlotSpecialRule(1);
        rule.beforeExtract(true, event);

        Assertions.assertEquals(1, entity.givenItems.size(), "Should give 1 item to entity");
        Assertions.assertEquals(4, world.getSlotContents(WORK_SPOT, 1).getCount(),
                "Slot should have 4 remaining after extracting 1");
    }

    @Test
    void takeFromSlot_shouldReturnContext_whenSlotEmpty() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 3);

        TestItemAcceptor entity = new TestItemAcceptor();
        BeforeExtractEvent<Boolean> event = new BeforeExtractEvent<>(
                world,
                entity,
                WORK_SPOT,
                Items.IRON_INGOT,
                () -> {},
                () -> Collections.singletonList(WORK_SPOT)
        );

        TakeFromSlotSpecialRule rule = new TakeFromSlotSpecialRule(1);
        rule.beforeExtract(true, event);

        Assertions.assertTrue(entity.givenItems.isEmpty(), "Should not give any items when slot is empty");
    }

    // ========== AddItemToContainerSpecialRule ==========

    @Test
    void addItemToContainer_shouldInsertIntoFirstOpenSlot() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 3)
                .withContainerSlot(WORK_SPOT, 0, new ItemStack(Items.DIAMOND, 1));

        ItemStack wheat = new ItemStack(Items.WHEAT, 1);
        AfterInsertItemEvent<Boolean> event = new AfterInsertItemEvent<>(
                world,
                wheat,
                new WorkedSpot<>(WORK_SPOT, 0),
                town -> town,
                town -> town,
                java.util.UUID.randomUUID()
        );

        AddItemToContainerSpecialRule rule = new AddItemToContainerSpecialRule();
        rule.afterInsertItem(true, event);

        Assertions.assertTrue(
                ca.bradj.questown.mc.Compat.isSameItem(world.getSlotContents(WORK_SPOT, 1), wheat),
                "Item should be in first open slot (slot 1)"
        );
    }

    @Test
    void addItem_givesTheItemBack_whenTheContainerIsFull() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 2)
                .withContainerSlot(WORK_SPOT, 0, new ItemStack(Items.DIAMOND))
                .withContainerSlot(WORK_SPOT, 1, new ItemStack(Items.COAL));

        Assertions.assertEquals(1, addItemRefusals(world));
        Assertions.assertEquals(Items.DIAMOND, itemInSlot(world, 0));
        Assertions.assertEquals(Items.COAL, itemInSlot(world, 1));
    }

    @Test
    void addItem_givesTheItemBack_whenTheBlockStoresNoItems() {
        TestWorldAccess world = new TestWorldAccess();

        Assertions.assertEquals(1, addItemRefusals(world));
    }

    @Test
    void addItem_keepsTheInsert_whenTheItemFits() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 2);

        Assertions.assertEquals(0, addItemRefusals(world));
        Assertions.assertEquals(Items.WHEAT, itemInSlot(world, 0));
    }

    @Test
    void addItem_isNoJobBlock_whenTheContainerIsFull() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 1)
                .withContainerSlot(WORK_SPOT, 0, new ItemStack(Items.WHEAT));

        Assertions.assertFalse(isAddItemJobBlock(world, ctx -> true));
    }

    @Test
    void addItem_isNoJobBlock_whenTheBlockStoresNoItems() {
        TestWorldAccess world = new TestWorldAccess();

        Assertions.assertFalse(isAddItemJobBlock(world, ctx -> true));
    }

    @Test
    void addItem_isAJobBlock_whenTheContainerHasAFreeSlot() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 2)
                .withContainerSlot(WORK_SPOT, 0, new ItemStack(Items.WHEAT));

        Assertions.assertTrue(isAddItemJobBlock(world, ctx -> true));
    }

    @Test
    void addItem_keepsTheJobsOwnBlockCheck() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 2);

        Assertions.assertFalse(isAddItemJobBlock(world, ctx -> false));
    }

    private static int addItemRefusals(TestWorldAccess world) {
        int[] refusals = {0};
        AfterInsertItemEvent<Boolean> event = new AfterInsertItemEvent<>(
                world,
                new ItemStack(Items.WHEAT, 1),
                new WorkedSpot<>(WORK_SPOT, 0),
                town -> town,
                town -> {
                    refusals[0]++;
                    return town;
                },
                java.util.UUID.randomUUID()
        );
        new AddItemToContainerSpecialRule().afterInsertItem(true, event);
        return refusals[0];
    }

    private static Item itemInSlot(TestWorldAccess world, int slot) {
        return world.getSlotContents(WORK_SPOT, slot).getItem();
    }

    private static boolean isAddItemJobBlock(
            TestWorldAccess world,
            Predicate<JobBlockTestContext> jobsOwnCheck
    ) {
        return runJobBlockCheck(
                world, new AddItemToContainerSpecialRule(), jobsOwnCheck
        ).test(contextAtWorkSpot(world));
    }

    private static JobBlockTestContext contextAtWorkSpot(
            TestWorldAccess world
    ) {
        return new JobBlockTestContext(
                world, null, WORK_SPOT,
                Collections::emptyList, Collections::emptyList,
                false, false
        );
    }

    // ========== RequireTwoFreeSpotsSpecialRule ==========

    @Test
    void requireTwoFreeSpots_shouldPassJobBlockCheck_whenTwoSlotsEmpty() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 4)
                .withContainerSlot(WORK_SPOT, 0, new ItemStack(Items.DIAMOND, 1))
                .withContainerSlot(WORK_SPOT, 1, new ItemStack(Items.COAL, 1));

        Predicate<JobBlockTestContext> captured = runJobBlockCheck(world);

        JobBlockTestContext ctx = new JobBlockTestContext(
                world, null, WORK_SPOT,
                Collections::emptyList, Collections::emptyList,
                false, false
        );

        Assertions.assertTrue(captured.test(ctx), "Should pass when 2 slots are empty");
    }

    @Test
    void requireTwoFreeSpots_shouldFailJobBlockCheck_whenOnlyOneSlotEmpty() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 3)
                .withContainerSlot(WORK_SPOT, 0, new ItemStack(Items.DIAMOND, 1))
                .withContainerSlot(WORK_SPOT, 1, new ItemStack(Items.COAL, 1));

        Predicate<JobBlockTestContext> captured = runJobBlockCheck(world);

        JobBlockTestContext ctx = new JobBlockTestContext(
                world, null, WORK_SPOT,
                Collections::emptyList, Collections::emptyList,
                false, false
        );

        Assertions.assertFalse(captured.test(ctx), "Should fail when only 1 slot is empty");
    }

    @Test
    void requireTwoFreeSpots_shouldFailJobBlockCheck_whenNotAContainer() {
        TestWorldAccess world = new TestWorldAccess();

        Predicate<JobBlockTestContext> captured = runJobBlockCheck(world);

        JobBlockTestContext ctx = new JobBlockTestContext(
                world, null, WORK_SPOT,
                Collections::emptyList, Collections::emptyList,
                false, false
        );

        Assertions.assertFalse(captured.test(ctx), "Should fail when not a container");
    }

    private static Predicate<JobBlockTestContext> runJobBlockCheck(TestWorldAccess world) {
        return runJobBlockCheck(
                world, new RequireTwoFreeSpotsSpecialRule(), ctx -> true
        );
    }

    private static Predicate<JobBlockTestContext> runJobBlockCheck(
            TestWorldAccess world,
            JobPhaseModifier rule,
            Predicate<JobBlockTestContext> jobBlockCheck
    ) {
        JobCheckReplacer jobCheckReplacer = new JobCheckReplacer(jobBlockCheck);
        SupplyRoomCheckReplacer supplyRoomCheckReplacer = new SupplyRoomCheckReplacer();

        BeforeInitEvent event = new BeforeInitEvent(
                () -> world,
                ItemCheckReplacer.doNotReplace(),
                ItemCheckReplacer.doNotReplace(),
                jobCheckReplacer,
                supplyRoomCheckReplacer
        );

        rule.beforeInit(event);

        return ctx -> JobCheckReplacer.withContext(jobCheckReplacer, ctx)
                .test(ctx.blockPos());
    }
}

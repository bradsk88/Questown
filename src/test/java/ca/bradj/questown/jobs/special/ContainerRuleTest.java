package ca.bradj.questown.jobs.special;

import ca.bradj.questown.InventoryFullStrategy;
import ca.bradj.questown.integration.InsertIntoSlotSpecialRule;
import ca.bradj.questown.integration.TakeFromSlotSpecialRule;
import ca.bradj.questown.integration.jobs.*;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.logic.IPredicateCollection;
import ca.bradj.questown.logic.PredicateCollection;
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
import java.util.Map;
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

        Assertions.assertEquals(1, refusalsAfterInsert(world, 1));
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

    @Test
    void insertIntoSlot_refusesAnInput_thatNoRecipeTakes() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 3);

        int refusals = refusalsAfterInsert(world, 0, Items.TROPICAL_FISH);

        Assertions.assertEquals(1, refusals);
        Assertions.assertTrue(world.getSlotContents(WORK_SPOT, 0).isEmpty());
    }

    @Test
    void insertIntoSlot_putsAnInputInTheSlot_whenARecipeTakesIt() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 3)
                .withSmeltRecipe(Items.COD, Items.COOKED_COD);

        int refusals = refusalsAfterInsert(world, 0, Items.COD);

        Assertions.assertEquals(0, refusals);
        Assertions.assertEquals(
                Items.COD, world.getSlotContents(WORK_SPOT, 0).getItem()
        );
    }

    @Test
    void insertIntoSlot_ingredientCheck_refusesAnInputNoRecipeTakes() {
        Predicate<MCHeldItem> ingredient = initedRawFishChecks().ingredient();

        Assertions.assertFalse(ingredient.test(held(Items.TROPICAL_FISH)));
    }

    @Test
    void insertIntoSlot_ingredientCheck_acceptsAnInputARecipeTakes() {
        Predicate<MCHeldItem> ingredient = initedRawFishChecks().ingredient();

        Assertions.assertTrue(ingredient.test(held(Items.COD)));
    }

    @Test
    void insertIntoSlot_toolCheck_refusesAnInputNoRecipeTakes() {
        Predicate<MCTownItem> tool = initedRawFishChecks().tool();

        Assertions.assertFalse(tool.test(town(Items.TROPICAL_FISH)));
        Assertions.assertTrue(tool.test(town(Items.COD)));
    }

    @Test
    void insertIntoSlot_toolCheck_keepsToolsThatAreNotTheInput() {
        Predicate<MCTownItem> tool = initedRawFishChecks().tool();

        Assertions.assertTrue(tool.test(town(Items.IRON_SWORD)));
    }

    @Test
    void insertIntoSlot_ingredientCheck_acceptsAnyItem_outsideTheInputSlot() {
        RawFishChecks checks = initedRawFishChecks(1);

        Assertions.assertTrue(checks.ingredient().test(held(Items.TROPICAL_FISH)));
    }

    private record RawFishChecks(
            Predicate<MCHeldItem> ingredient,
            Predicate<MCTownItem> tool
    ) {
    }

    private static RawFishChecks initedRawFishChecks() {
        return initedRawFishChecks(0);
    }

    private static RawFishChecks initedRawFishChecks(int slot) {
        TestWorldAccess world = new TestWorldAccess()
                .withSmeltRecipe(Items.COD, Items.COOKED_COD);
        ItemCheckReplacer<MCHeldItem> ingredient = new ItemCheckReplacer<>(
                checkOf(i -> isRawFish(i.toItem().get()))
        );
        ItemCheckReplacer<MCTownItem> tool = new ItemCheckReplacer<>(
                checkOf(i -> isRawFish(i.get()) || i.get() == Items.IRON_SWORD)
        );
        BeforeInitEvent event = new BeforeInitEvent(
                () -> world,
                ingredient,
                ItemCheckReplacer.doNotReplace(),
                ItemCheckReplacer.allOf(List.of(tool)),
                new JobCheckReplacer(ctx -> true),
                new SupplyRoomCheckReplacer()
        );
        new InsertIntoSlotSpecialRule(slot).beforeInit(event);
        return new RawFishChecks(
                ItemCheckReplacer.withItems(Map.of(0, ingredient), List::of)
                                 .get(0),
                ItemCheckReplacer.withItems(Map.of(0, tool), List::of).get(0)
        );
    }

    private static boolean isRawFish(Item item) {
        return item == Items.COD || item == Items.TROPICAL_FISH;
    }

    private static <ITEM> PredicateCollection<ITEM, ITEM> checkOf(
            Predicate<ITEM> accepts
    ) {
        return PredicateCollection.wrap(
                new IPredicateCollection<ITEM>() {
                    @Override
                    public boolean isEmpty() {
                        return false;
                    }

                    @Override
                    public boolean test(ITEM item) {
                        return accepts.test(item);
                    }
                },
                IPredicateCollection::isEmpty,
                Predicate::test,
                "test check"
        );
    }

    private static MCHeldItem held(Item item) {
        return MCHeldItem.fromTown(item);
    }

    private static MCTownItem town(Item item) {
        return MCTownItem.fromMCItemStack(item.getDefaultInstance());
    }

    private static int refusalsAfterInsert(TestWorldAccess world, int slot) {
        return refusalsAfterInsert(world, slot, Items.COAL);
    }

    private static int refusalsAfterInsert(
            TestWorldAccess world,
            int slot,
            Item inserted
    ) {
        int[] refusals = {0};
        AfterInsertItemEvent<Boolean> event = new AfterInsertItemEvent<>(
                world,
                new ItemStack(inserted, 1),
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
    void addItemToContainer_shouldReturnContext_whenContainerFull() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 2)
                .withContainerSlot(WORK_SPOT, 0, new ItemStack(Items.DIAMOND, 1))
                .withContainerSlot(WORK_SPOT, 1, new ItemStack(Items.COAL, 1));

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
        // Should not throw — just logs an error about lost item
        rule.afterInsertItem(true, event);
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
        JobCheckReplacer jobCheckReplacer = new JobCheckReplacer(ctx -> true);
        SupplyRoomCheckReplacer supplyRoomCheckReplacer = new SupplyRoomCheckReplacer();

        BeforeInitEvent event = new BeforeInitEvent(
                () -> world,
                ItemCheckReplacer.doNotReplace(),
                ItemCheckReplacer.doNotReplace(),
                ItemCheckReplacer.doNotReplace(),
                jobCheckReplacer,
                supplyRoomCheckReplacer
        );

        RequireTwoFreeSpotsSpecialRule rule = new RequireTwoFreeSpotsSpecialRule();
        rule.beforeInit(event);

        return ctx -> JobCheckReplacer.withContext(jobCheckReplacer, ctx).test(ctx.blockPos());
    }
}

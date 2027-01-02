package ca.bradj.questown.jobs.special;

import ca.bradj.questown.integration.jobs.AfterInsertItemEvent;
import ca.bradj.questown.integration.jobs.BeforeInitEvent;
import ca.bradj.questown.integration.jobs.ItemCheckReplacer;
import ca.bradj.questown.integration.jobs.JobCheckReplacer;
import ca.bradj.questown.integration.jobs.SupplyRoomCheckReplacer;
import ca.bradj.questown.jobs.JobBlockTestContext;
import ca.bradj.questown.jobs.WorkedSpot;
import ca.bradj.questown.world.TestWorldAccess;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Collections;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

class AddItemToContainerSpecialRuleTest {

    private static final BlockPos WORK_SPOT = new BlockPos(10, 64, 10);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void insert_putsTheItemInTheFirstFreeSlot_soStoredItemsStay() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 3)
                .withContainerSlot(WORK_SPOT, 0, new ItemStack(Items.DIAMOND));

        Assertions.assertEquals(0, refusalsAfterInsert(world));
        Assertions.assertEquals(Items.DIAMOND, itemInSlot(world, 0));
        Assertions.assertEquals(Items.WHEAT, itemInSlot(world, 1));
    }

    @Test
    void insert_isRefused_soTheVillagerKeepsTheItem_whenTheContainerIsFull() {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, 2)
                .withContainerSlot(WORK_SPOT, 0, new ItemStack(Items.DIAMOND))
                .withContainerSlot(WORK_SPOT, 1, new ItemStack(Items.COAL));

        Assertions.assertEquals(1, refusalsAfterInsert(world));
        Assertions.assertEquals(Items.DIAMOND, itemInSlot(world, 0));
        Assertions.assertEquals(Items.COAL, itemInSlot(world, 1));
    }

    @Test
    void insert_isRefused_soTheVillagerKeepsTheItem_whenNothingIsStored() {
        TestWorldAccess world = new TestWorldAccess();

        Assertions.assertEquals(1, refusalsAfterInsert(world));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("jobBlockCases")
    void jobBlockCheck_skipsBlocksThatCanTakeNoItem(
            String reason,
            Supplier<TestWorldAccess> world,
            Predicate<JobBlockTestContext> jobsOwnCheck,
            boolean expectedJobBlock
    ) {
        TestWorldAccess w = world.get();

        boolean isJobBlock = jobBlockCheckAfterInit(w, jobsOwnCheck)
                .test(contextAtWorkSpot(w));

        Assertions.assertEquals(expectedJobBlock, isJobBlock, reason);
    }

    private static Stream<Arguments> jobBlockCases() {
        Predicate<JobBlockTestContext> passes = ctx -> true;
        Predicate<JobBlockTestContext> fails = ctx -> false;
        return Stream.of(
                Arguments.of(
                        "full: an insert there would be refused",
                        holding(1, 1),
                        passes, false
                ),
                Arguments.of(
                        "stores nothing (ender chest): every insert is refused",
                        noStorage(),
                        passes, false
                ),
                Arguments.of(
                        "a free slot: the item fits",
                        holding(2, 1),
                        passes, true
                ),
                Arguments.of(
                        "a free slot but the job's own check fails",
                        holding(2, 0),
                        fails, false
                )
        );
    }

    private static Supplier<TestWorldAccess> holding(int slots, int filled) {
        return () -> containerHolding(slots, filled);
    }

    private static Supplier<TestWorldAccess> noStorage() {
        return TestWorldAccess::new;
    }

    private static TestWorldAccess containerHolding(int slots, int filled) {
        TestWorldAccess world = new TestWorldAccess()
                .withContainer(WORK_SPOT, slots);
        for (int i = 0; i < filled; i++) {
            world.withContainerSlot(WORK_SPOT, i, new ItemStack(Items.WHEAT));
        }
        return world;
    }

    private static int refusalsAfterInsert(TestWorldAccess world) {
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
                UUID.randomUUID()
        );
        new AddItemToContainerSpecialRule().afterInsertItem(true, event);
        return refusals[0];
    }

    private static Item itemInSlot(TestWorldAccess world, int slot) {
        return world.getSlotContents(WORK_SPOT, slot).getItem();
    }

    private static Predicate<JobBlockTestContext> jobBlockCheckAfterInit(
            TestWorldAccess world,
            Predicate<JobBlockTestContext> jobsOwnCheck
    ) {
        JobCheckReplacer jobCheck = new JobCheckReplacer(jobsOwnCheck);
        new AddItemToContainerSpecialRule().beforeInit(new BeforeInitEvent(
                () -> world,
                ItemCheckReplacer.doNotReplace(),
                ItemCheckReplacer.doNotReplace(),
                jobCheck,
                new SupplyRoomCheckReplacer()
        ));
        return ctx -> JobCheckReplacer.withContext(jobCheck, ctx)
                .test(ctx.blockPos());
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
}

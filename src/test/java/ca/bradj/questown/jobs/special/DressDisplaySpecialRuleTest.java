package ca.bradj.questown.jobs.special;

import ca.bradj.questown.integration.jobs.AfterInsertItemEvent;
import ca.bradj.questown.jobs.WorkedSpot;
import ca.bradj.questown.world.TestWorldAccess;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DressDisplaySpecialRuleTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void occupiedFrameReturnsSwordToVillager() {
        TestWorldAccess world = new TestWorldAccess();
        ItemStack original = new ItemStack(Items.STONE_SWORD);
        world.setDisplay(BlockPos.ZERO, List.of(original));

        assertEquals(true, insert(world));
        assertSame(original, world.getDisplaySlots(BlockPos.ZERO).get(0));
        assertTrue(world.dropped.isEmpty());
    }

    @Test
    void failedWriteReturnsSwordToVillager() {
        TestWorldAccess world = new TestWorldAccess() {
            @Override
            public boolean setDisplaySlot(BlockPos pos, int slot, ItemStack item) {
                return false;
            }
        };
        world.setDisplay(BlockPos.ZERO, List.of(ItemStack.EMPTY));

        assertEquals(true, insert(world));
        assertTrue(world.dropped.isEmpty());
    }

    @Test
    void emptyFrameReceivesSwordOnce() {
        TestWorldAccess world = new TestWorldAccess();
        world.setDisplay(BlockPos.ZERO, List.of(ItemStack.EMPTY));

        assertNull(insert(world));
        assertTrue(world.getDisplaySlots(BlockPos.ZERO).get(0).is(Items.STONE_SWORD));
        assertTrue(world.dropped.isEmpty());
    }

    @Test
    void occupiedBootSlotReturnsBootsEvenWhenTheRestOfTheStandIsEmpty() {
        TestWorldAccess world = new TestWorldAccess();
        ItemStack original = new ItemStack(Items.LEATHER_BOOTS);
        world.setDisplay(BlockPos.ZERO, List.of(original, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));

        assertEquals(true, insert(world, new ItemStack(Items.IRON_BOOTS)));
        assertSame(original, world.getDisplaySlots(BlockPos.ZERO).get(0));
        assertTrue(world.dropped.isEmpty());
    }

    private Boolean insert(TestWorldAccess world) {
        return insert(world, new ItemStack(Items.STONE_SWORD));
    }

    private Boolean insert(TestWorldAccess world, ItemStack item) {
        return new DressDisplaySpecialRule().afterInsertItem(false, new AfterInsertItemEvent<>(
                world, item, new WorkedSpot<>(BlockPos.ZERO, 1),
                ctx -> ctx, ctx -> !ctx, UUID.randomUUID()
        ));
    }
}

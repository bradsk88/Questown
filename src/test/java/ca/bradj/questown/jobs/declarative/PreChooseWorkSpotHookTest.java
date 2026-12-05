package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.jobs.SpecialRules;
import ca.bradj.questown.jobs.WorkPosition;
import ca.bradj.questown.jobs.special.DressDisplaySpecialRule;
import ca.bradj.questown.world.TestWorldAccess;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

class PreChooseWorkSpotHookTest {

    private static final BlockPos EMPTY = new BlockPos(0, 0, 0);
    private static final BlockPos FULLEST = new BlockPos(2, 0, 0);
    private static final BlockPos ONE = new BlockPos(4, 0, 0);
    private static final List<String> DRESS = List.of(SpecialRules.DRESS_DISPLAY);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        SpecialRulesRegistry.resetForTesting();
        SpecialRulesRegistry.registerSpecialRule(
                new ResourceLocation("questown", SpecialRules.DRESS_DISPLAY), new DressDisplaySpecialRule());
        SpecialRulesRegistry.finalizeForServer();
    }

    private static TestWorldAccess stands() {
        TestWorldAccess world = new TestWorldAccess();
        world.setDisplay(EMPTY, List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        world.setDisplay(FULLEST, List.of(new ItemStack(Items.LEATHER_BOOTS), new ItemStack(Items.LEATHER_LEGGINGS),
                new ItemStack(Items.LEATHER_CHESTPLATE), ItemStack.EMPTY));
        world.setDisplay(ONE, List.of(new ItemStack(Items.LEATHER_BOOTS), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        return world;
    }

    private static ArrayList<WorkPosition<BlockPos>> spots(BlockPos... blocks) {
        ArrayList<WorkPosition<BlockPos>> out = new ArrayList<>();
        for (BlockPos b : blocks) {
            out.add(new WorkPosition<>(b, b.north()));
        }
        return out;
    }

    private static List<BlockPos> blocks(List<WorkPosition<BlockPos>> spots) {
        return spots.stream().map(WorkPosition::jobBlock).toList();
    }

    @Test
    void dressDisplay_triesTheFullestDisplayFirst() {
        List<WorkPosition<BlockPos>> out = PreChooseWorkSpotHook.sort(spots(EMPTY, FULLEST, ONE), DRESS, stands());
        Assertions.assertEquals(List.of(FULLEST, ONE, EMPTY), blocks(out));
    }

    @Test
    void dressDisplay_ordersByFilledSlots() {
        Comparator<BlockPos> order = PreChooseWorkSpotHook.run(DRESS, stands());
        Assertions.assertTrue(order.compare(FULLEST, ONE) < 0);
        Assertions.assertTrue(order.compare(ONE, EMPTY) < 0);
    }

    @Test
    void withoutAPreferringRule_theOrderIsKept() {
        List<WorkPosition<BlockPos>> out = PreChooseWorkSpotHook.sort(
                spots(EMPTY, FULLEST, ONE), List.of(SpecialRules.REMOVE_FROM_WORLD), stands());
        Assertions.assertEquals(List.of(EMPTY, FULLEST, ONE), blocks(out));
    }

    @Test
    void withoutAWorld_theOrderIsKept() {
        List<WorkPosition<BlockPos>> out = PreChooseWorkSpotHook.sort(spots(EMPTY, FULLEST, ONE), DRESS, null);
        Assertions.assertEquals(List.of(EMPTY, FULLEST, ONE), blocks(out));
    }
}

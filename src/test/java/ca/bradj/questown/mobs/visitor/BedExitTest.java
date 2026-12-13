package ca.bradj.questown.mobs.visitor;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

class BedExitTest {

    private static final BlockPos DOOR = new BlockPos(0, 64, 0);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void aBedHeadJustInsideTheDoor_blocksIt() {
        List<BlockPos> bed = List.of(new BlockPos(0, 64, 1), new BlockPos(0, 64, 2));

        Assertions.assertTrue(BedExit.blocksTheDoor(bed, DOOR));
    }

    @Test
    void aBedFootJustInsideTheDoor_blocksIt() {
        BlockPos door = new BlockPos(1, 64, 0);
        List<BlockPos> bed = List.of(new BlockPos(1, 64, 2), new BlockPos(1, 64, 1));

        Assertions.assertTrue(BedExit.blocksTheDoor(bed, door));
    }

    @Test
    void aBedAgainstTheFarWall_leavesTheDoorClear() {
        List<BlockPos> bed = List.of(new BlockPos(2, 64, 2), new BlockPos(2, 64, 3));

        Assertions.assertFalse(BedExit.blocksTheDoor(bed, DOOR));
    }

    @Test
    void aBedDiagonalToTheDoor_leavesItClear() {
        List<BlockPos> bed = List.of(new BlockPos(1, 64, 1), new BlockPos(1, 64, 2));

        Assertions.assertFalse(BedExit.blocksTheDoor(bed, DOOR));
    }

    @Test
    void aBedOneLevelDown_leavesTheDoorClear() {
        List<BlockPos> bed = List.of(new BlockPos(0, 63, 0), new BlockPos(0, 63, 1));

        Assertions.assertFalse(BedExit.blocksTheDoor(bed, DOOR));
    }

    @Test
    void aVanillaBed_coversItsHeadAndFoot() {
        BlockState head = Blocks.RED_BED.defaultBlockState()
                                        .setValue(BedBlock.FACING, Direction.SOUTH)
                                        .setValue(BedBlock.PART, BedPart.HEAD);
        BlockPos pos = new BlockPos(0, 64, 2);

        Assertions.assertEquals(List.of(pos, new BlockPos(0, 64, 1)), BedExit.cellsOf(head, pos));
    }
}

package ca.bradj.questown.mobs.visitor;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class BedExitTest {

    private static final BlockPos DOOR = new BlockPos(0, 64, 0);

    /** The day-14 bedroom: the bed's head on the only cell inside the door. */
    @Test
    void aBedHeadJustInsideTheDoor_blocksIt() {
        Assertions.assertTrue(BedExit.blocksTheDoor(List.of(new BlockPos(0, 64, 1), new BlockPos(0, 64, 2)), DOOR));
    }

    @Test
    void aBedFootJustInsideTheDoor_blocksIt() {
        Assertions.assertTrue(BedExit.blocksTheDoor(List.of(new BlockPos(1, 64, 2), new BlockPos(1, 64, 1)), new BlockPos(1, 64, 0)));
    }

    @Test
    void aBedAgainstTheFarWall_leavesTheDoorClear() {
        Assertions.assertFalse(BedExit.blocksTheDoor(List.of(new BlockPos(2, 64, 2), new BlockPos(2, 64, 3)), DOOR));
    }

    /** Diagonal to the door, the cell straight in is still free. */
    @Test
    void aBedDiagonalToTheDoor_leavesItClear() {
        Assertions.assertFalse(BedExit.blocksTheDoor(List.of(new BlockPos(1, 64, 1), new BlockPos(1, 64, 2)), DOOR));
    }
}

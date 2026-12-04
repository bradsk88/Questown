package ca.bradj.questown.mobs.visitor;

import net.minecraft.core.BlockPos;

import java.util.Collection;

/**
 * Where a villager stands up. A villager can't stand on a bed under a two-block ceiling, so a bed on the
 * cell just inside a room's door walls off the rest of the room: waking beside it would trap the villager.
 */
final class BedExit {

    private BedExit() {
    }

    /** True when a cell of the bed is next to the door, at the door's level. */
    static boolean blocksTheDoor(Collection<BlockPos> bedCells, BlockPos door) {
        return bedCells.stream().anyMatch(c -> c.getY() == door.getY() && c.distManhattan(door) == 1);
    }
}

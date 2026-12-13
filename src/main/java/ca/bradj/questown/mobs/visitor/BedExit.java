package ca.bradj.questown.mobs.visitor;

import ca.bradj.questown.town.interfaces.RoomsHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Where a villager stands up when it wakes. A villager can't stand on a bed
 * under a two-block ceiling, so a bed on the cell just inside a room's door
 * walls off the rest of the room: waking beside it would trap the villager.
 */
final class BedExit {

    private BedExit() {
    }

    static Vec3 standAt(
            EntityType<?> type,
            Level level,
            @Nullable RoomsHolder rooms,
            BlockPos bedPos,
            BlockState bed,
            Direction facing,
            float yRot
    ) {
        Optional<BlockPos> door = rooms == null
                ? Optional.empty()
                : rooms.findDoorOfRoomContaining(bedPos);
        if (door.isPresent() && blocksTheDoor(cellsOf(bed, bedPos), door.get())) {
            return Vec3.atBottomCenterOf(door.get());
        }
        return BedBlock.findStandUpPosition(type, level, bedPos, facing, yRot)
                       .orElseGet(() -> doorwayOrAboveBed(door, bedPos));
    }

    /** No free floor beside the bed: the room's doorway, else on the bed. */
    private static Vec3 doorwayOrAboveBed(Optional<BlockPos> door, BlockPos bedPos) {
        if (door.isPresent()) {
            return Vec3.atBottomCenterOf(door.get());
        }
        BlockPos above = bedPos.above();
        return new Vec3(above.getX() + 0.5D, above.getY() + 0.1D, above.getZ() + 0.5D);
    }

    /** A vanilla bed is two blocks; a hospital bed is one. */
    static List<BlockPos> cellsOf(BlockState bed, BlockPos pos) {
        if (bed.getBlock() instanceof BedBlock) {
            return List.of(pos, pos.relative(BedBlock.getConnectedDirection(bed)));
        }
        return List.of(pos);
    }

    /** True when a cell of the bed is next to the door, at the door's level. */
    static boolean blocksTheDoor(Collection<BlockPos> bedCells, BlockPos door) {
        return bedCells.stream().anyMatch(
                c -> c.getY() == door.getY() && c.distManhattan(door) == 1
        );
    }
}

package ca.bradj.questown.town.recreation;

import ca.bradj.questown.blocks.SeatingMarkerBlock;
import ca.bradj.roomrecipes.adapter.RoomRecipeMatch;
import ca.bradj.roomrecipes.core.space.InclusiveSpace;
import ca.bradj.roomrecipes.serialization.MCRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Finds the seating markers in a town's registered rooms. A marker outside every room is not a seat. */
public final class RecreationSiteScanner {

    private RecreationSiteScanner() {
    }

    /** Carpet, moss and a thin layer of snow are floor coverings a villager stands on, not furniture. */
    private static final double FLOOR_COVERING_HEIGHT = 3.0 / 16.0;

    public static RecreationSites scan(BlockGetter level, Collection<RoomRecipeMatch<MCRoom>> rooms) {
        return scan(level, rooms, List.of());
    }

    /** As above, plus the town's placed markers, wherever they are (a marker in a room counts once). */
    public static RecreationSites scan(
            BlockGetter level, Collection<RoomRecipeMatch<MCRoom>> rooms, Collection<BlockPos> placedMarkers
    ) {
        List<Seat> seats = new ArrayList<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        for (BlockPos pos : placedMarkers) {
            Seat seat = seatAt(level, pos);
            if (seat != null && seen.add(pos)) {
                seats.add(seat);
            }
        }
        for (RoomRecipeMatch<MCRoom> match : rooms) {
            for (BlockPos pos : interior(match.getRoom())) {
                Seat seat = seatAt(level, pos);
                if (seat != null && seen.add(pos)) {
                    seats.add(seat);
                }
            }
        }
        return new RecreationSites(seats);
    }

    /** A seating marker at {@code pos}, facing its white line, or null. */
    static @Nullable Seat seatAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof SeatingMarkerBlock)) {
            return null;
        }
        Direction facing = state.getValue(SeatingMarkerBlock.FACING);
        return new Seat(pos, Seat.Height.MARKER, facing);
    }

    public static boolean isSeat(BlockGetter level, BlockPos pos) {
        return seatAt(level, pos) != null;
    }

    /** Room to stand: open or a floor covering at {@code pos}, clear above, and something solid below. */
    public static boolean isStandable(BlockGetter level, BlockPos pos) {
        VoxelShape at = level.getBlockState(pos).getCollisionShape(level, pos);
        return (at.isEmpty() || isFloorCovering(at))
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }

    /** A thin layer over the whole cell, like carpet; a plate or a pressure plate is smaller. */
    private static boolean isFloorCovering(VoxelShape shape) {
        return shape.max(Direction.Axis.Y) <= FLOOR_COVERING_HEIGHT
                && shape.min(Direction.Axis.X) <= 0 && shape.max(Direction.Axis.X) >= 1
                && shape.min(Direction.Axis.Z) <= 0 && shape.max(Direction.Axis.Z) >= 1;
    }

    private static List<BlockPos> interior(MCRoom room) {
        List<BlockPos> cells = new ArrayList<>();
        for (InclusiveSpace space : room.getSpaces()) {
            for (int x = space.getWestX(); x <= space.getEastX(); x++) {
                for (int z = space.getNorthZ(); z <= space.getSouthZ(); z++) {
                    cells.add(new BlockPos(x, room.yCoord, z));
                }
            }
        }
        return cells;
    }
}

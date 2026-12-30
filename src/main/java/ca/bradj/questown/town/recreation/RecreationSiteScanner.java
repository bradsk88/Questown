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

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Finds a town's seats: the seating markers registered to it, wherever
 * they are, and any other marker inside its registered rooms.
 */
public final class RecreationSiteScanner {

    private RecreationSiteScanner() {
    }

    /**
     * Carpet, moss and a thin layer of snow are floor coverings a villager
     * stands on, not furniture.
     */
    private static final double FLOOR_COVERING_HEIGHT = 3.0 / 16.0;

    /** A marker that is both registered and in a room counts once. */
    static RecreationSites scan(
            BlockGetter level,
            Collection<RoomRecipeMatch<MCRoom>> rooms,
            Collection<BlockPos> seatingMarkers
    ) {
        List<Seat> seats = new ArrayList<>();
        for (BlockPos pos : candidatePositions(rooms, seatingMarkers)) {
            seatAt(level, pos).ifPresent(seats::add);
        }
        return new RecreationSites(seats);
    }

    private static Set<BlockPos> candidatePositions(
            Collection<RoomRecipeMatch<MCRoom>> rooms,
            Collection<BlockPos> seatingMarkers
    ) {
        Set<BlockPos> candidates = new LinkedHashSet<>(seatingMarkers);
        for (RoomRecipeMatch<MCRoom> match : rooms) {
            candidates.addAll(interior(match.getRoom()));
        }
        return candidates;
    }

    /** A seating marker at {@code pos}, facing its white line. */
    static Optional<Seat> seatAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof SeatingMarkerBlock)) {
            return Optional.empty();
        }
        Direction facing = state.getValue(SeatingMarkerBlock.FACING);
        return Optional.of(new Seat(pos, facing));
    }

    static boolean isSeat(BlockGetter level, BlockPos pos) {
        return seatAt(level, pos).isPresent();
    }

    /**
     * Room to stand: open or a floor covering at {@code pos}, clear above,
     * and something solid below.
     */
    public static boolean isStandable(BlockGetter level, BlockPos pos) {
        VoxelShape at = collision(level, pos);
        return (at.isEmpty() || isFloorCovering(at))
                && collision(level, pos.above()).isEmpty()
                && !collision(level, pos.below()).isEmpty();
    }

    private static VoxelShape collision(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos);
    }

    /**
     * A thin layer over the whole cell, like carpet; a plate or a pressure
     * plate is smaller.
     */
    private static boolean isFloorCovering(VoxelShape shape) {
        return shape.max(Direction.Axis.Y) <= FLOOR_COVERING_HEIGHT
                && spansTheCell(shape, Direction.Axis.X)
                && spansTheCell(shape, Direction.Axis.Z);
    }

    private static boolean spansTheCell(VoxelShape shape, Direction.Axis a) {
        return shape.min(a) <= 0 && shape.max(a) >= 1;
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

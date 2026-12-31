package ca.bradj.questown.blocks;

import ca.bradj.questown.QT;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Collection;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A bed is two blocks of one kind with one facing: a foot, and a head one
 * block toward that facing. A block with only one of the two is a lone half.
 */
public class WholeBeds {

    private WholeBeds() {}

    public static void place(
            ServerLevel level,
            BlockPos foot,
            Direction facing
    ) {
        BlockState bed = Blocks.RED_BED.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        level.setBlockAndUpdate(foot, withPart(bed, BedPart.FOOT));
        level.setBlockAndUpdate(
                foot.relative(facing),
                withPart(bed, BedPart.HEAD)
        );
    }

    /** Returns whether any block was removed. */
    public static boolean removeLoneHalves(
            ServerLevel level,
            Collection<BlockPos> candidates
    ) {
        return removeLoneHalves(
                candidates,
                level::getBlockState,
                pos -> removeLoneHalf(level, pos)
        );
    }

    /** Returns whether any block was removed. */
    static boolean removeLoneHalves(
            Collection<BlockPos> candidates,
            Function<BlockPos, BlockState> stateAt,
            Consumer<BlockPos> removeHalf
    ) {
        boolean removedAny = false;
        for (BlockPos pos : candidates) {
            if (isLoneHalf(pos, stateAt)) {
                removeHalf.accept(pos);
                removedAny = true;
            }
        }
        return removedAny;
    }

    static boolean isLoneHalf(
            BlockPos pos,
            Function<BlockPos, BlockState> stateAt
    ) {
        BlockState half = stateAt.apply(pos);
        if (!isBedHalf(half)) {
            return false;
        }
        BlockState other = stateAt.apply(otherHalfPos(pos, half));
        return !isOtherHalfOf(half, other);
    }

    static BlockPos footPos(
            BlockPos pos,
            BlockState half
    ) {
        if (partOf(half) == BedPart.FOOT) {
            return pos;
        }
        return otherHalfPos(pos, half);
    }

    private static void removeLoneHalf(
            ServerLevel level,
            BlockPos pos
    ) {
        BlockState half = level.getBlockState(pos);
        BlockPos foot = footPos(pos, half);
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        QT.FLAG_LOGGER.warn(
                "[whole-beds] removed a lone bed {} at {} {} {} "
                        + "(rooms count only whole beds); "
                        + "use /_qtdev place_bed {} {} {} {} "
                        + "to place a whole bed",
                partOf(half).getSerializedName(),
                pos.getX(), pos.getY(), pos.getZ(),
                foot.getX(), foot.getY(), foot.getZ(),
                facingOf(half).getName()
        );
    }

    private static boolean isBedHalf(BlockState state) {
        return state.hasProperty(BlockStateProperties.BED_PART)
                && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING);
    }

    private static boolean isOtherHalfOf(
            BlockState half,
            BlockState other
    ) {
        return other.is(half.getBlock())
                && partOf(other) != partOf(half)
                && facingOf(other) == facingOf(half);
    }

    private static BlockPos otherHalfPos(
            BlockPos pos,
            BlockState half
    ) {
        Direction facing = facingOf(half);
        if (partOf(half) == BedPart.FOOT) {
            return pos.relative(facing);
        }
        return pos.relative(facing.getOpposite());
    }

    private static Direction facingOf(BlockState half) {
        return half.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    private static BedPart partOf(BlockState half) {
        return half.getValue(BlockStateProperties.BED_PART);
    }

    private static BlockState withPart(
            BlockState bed,
            BedPart part
    ) {
        return bed.setValue(BlockStateProperties.BED_PART, part);
    }
}

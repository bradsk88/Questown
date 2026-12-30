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
import java.util.function.Predicate;

/**
 * A bed is two blocks of one kind with one facing: a foot, and a head one
 * block toward that facing. A block with only one of the two is a lone half.
 */
public class LoneBedHalves {

    private LoneBedHalves() {}

    /** Returns whether any block was removed. */
    public static boolean removeAll(
            ServerLevel level,
            Collection<BlockPos> candidates
    ) {
        return removeAll(
                candidates,
                level::getBlockState,
                pos -> level.setBlockAndUpdate(
                        pos, Blocks.AIR.defaultBlockState()
                ),
                message -> QT.FLAG_LOGGER.warn(message)
        );
    }

    /**
     * Warns once for each lone half: that it was removed, or that setToAir
     * was refused. Returns whether any block was removed.
     */
    static boolean removeAll(
            Collection<BlockPos> candidates,
            Function<BlockPos, BlockState> stateAt,
            Predicate<BlockPos> setToAir,
            Consumer<String> warn
    ) {
        boolean removedAny = false;
        for (BlockPos pos : candidates) {
            if (removeAndWarnIfLone(pos, stateAt, setToAir, warn)) {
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

    private static boolean removeAndWarnIfLone(
            BlockPos pos,
            Function<BlockPos, BlockState> stateAt,
            Predicate<BlockPos> setToAir,
            Consumer<String> warn
    ) {
        if (!isLoneHalf(pos, stateAt)) {
            return false;
        }
        BlockState half = stateAt.apply(pos);
        if (!setToAir.test(pos)) {
            warn.accept(notRemovedMessage(pos, half));
            return false;
        }
        warn.accept(removedMessage(pos, half));
        return true;
    }

    private static String removedMessage(
            BlockPos pos,
            BlockState half
    ) {
        BlockPos foot = footPos(pos, half);
        return String.format(
                "[whole-beds] removed a lone bed %s at %d %d %d "
                        + "(rooms count only whole beds); "
                        + "use /_qtdev place_bed %d %d %d %s "
                        + "to place a whole bed",
                partOf(half).getSerializedName(),
                pos.getX(), pos.getY(), pos.getZ(),
                foot.getX(), foot.getY(), foot.getZ(),
                facingOf(half).getName()
        );
    }

    private static String notRemovedMessage(
            BlockPos pos,
            BlockState half
    ) {
        return String.format(
                "[whole-beds] could not remove a lone bed %s at %d %d %d",
                partOf(half).getSerializedName(),
                pos.getX(), pos.getY(), pos.getZ()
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
}

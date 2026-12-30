package ca.bradj.questown.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Optional;
import java.util.function.BiPredicate;

/** Places a red bed as a foot and a head one block toward its facing. */
public class WholeBeds {

    private WholeBeds() {}

    /** Returns the half the level refused, or empty when both are set. */
    public static Optional<BedPart> place(
            ServerLevel level,
            BlockPos foot,
            Direction facing
    ) {
        return place(foot, facing, (pos, state) -> holdsAfterSet(
                level, pos, state
        ));
    }

    /**
     * Sets the foot, then the head. The head is not set when the foot is
     * refused. Returns the refused half, or empty when both were set.
     */
    static Optional<BedPart> place(
            BlockPos foot,
            Direction facing,
            BiPredicate<BlockPos, BlockState> setBlock
    ) {
        BlockState bed = Blocks.RED_BED.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        if (!setBlock.test(foot, withPart(bed, BedPart.FOOT))) {
            return Optional.of(BedPart.FOOT);
        }
        BlockPos head = foot.relative(facing);
        if (!setBlock.test(head, withPart(bed, BedPart.HEAD))) {
            return Optional.of(BedPart.HEAD);
        }
        return Optional.empty();
    }

    private static boolean holdsAfterSet(
            ServerLevel level,
            BlockPos pos,
            BlockState state
    ) {
        return level.setBlockAndUpdate(pos, state)
                || level.getBlockState(pos) == state;
    }

    private static BlockState withPart(
            BlockState bed,
            BedPart part
    ) {
        return bed.setValue(BlockStateProperties.BED_PART, part);
    }
}

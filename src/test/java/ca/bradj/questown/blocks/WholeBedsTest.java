package ca.bradj.questown.blocks;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/** Which bed blocks the town removes as lone halves. */
class WholeBedsTest {

    private static final BlockPos FOOT = new BlockPos(0, 64, 0);
    private static final BlockPos HEAD = FOOT.relative(Direction.EAST);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private record Case(
            String why,
            BlockState atFoot,
            BlockState atHead,
            BlockPos checked,
            boolean lone
    ) {
        @Override
        public String toString() {
            return why;
        }
    }

    static Stream<Arguments> cases() {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState foot = half(Blocks.RED_BED, Direction.EAST, BedPart.FOOT);
        BlockState head = half(Blocks.RED_BED, Direction.EAST, BedPart.HEAD);
        BlockState northHead = half(
                Blocks.RED_BED, Direction.NORTH, BedPart.HEAD
        );
        BlockState blueHead = half(
                Blocks.BLUE_BED, Direction.EAST, BedPart.HEAD
        );
        return Stream.of(
                new Case("a foot with its head is a whole bed",
                        foot, head, FOOT, false),
                new Case("a head with its foot is a whole bed",
                        foot, head, HEAD, false),
                new Case("a foot with nothing at its head end is lone",
                        foot, air, FOOT, true),
                new Case("a head with nothing at its foot end is lone",
                        air, head, HEAD, true),
                new Case("a foot beside a head facing elsewhere is lone",
                        foot, northHead, FOOT, true),
                new Case("a foot beside another foot is lone",
                        foot, foot, FOOT, true),
                new Case("a foot beside another colour's head is lone",
                        foot, blueHead, FOOT, true),
                new Case("a block that is not a bed is never a lone half",
                        Blocks.STONE.defaultBlockState(), air, FOOT, false)
        ).map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void isLoneHalf(Case c) {
        Function<BlockPos, BlockState> world = world(c.atFoot, c.atHead);

        Assertions.assertEquals(c.lone, WholeBeds.isLoneHalf(c.checked, world));
    }

    @Test
    void aLoneHeadsFoot_isOneBlockBehindItsFacing_soPlaceBedRebuildsIt() {
        BlockState head = half(Blocks.RED_BED, Direction.SOUTH, BedPart.HEAD);
        BlockPos at = new BlockPos(5, 64, 5);

        Assertions.assertEquals(
                new BlockPos(5, 64, 4),
                WholeBeds.footPos(at, head)
        );
    }

    private static Function<BlockPos, BlockState> world(
            BlockState atFoot,
            BlockState atHead
    ) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        blocks.put(FOOT, atFoot);
        blocks.put(HEAD, atHead);
        return p -> blocks.getOrDefault(p, Blocks.AIR.defaultBlockState());
    }

    private static BlockState half(
            Block bed,
            Direction facing,
            BedPart part
    ) {
        return bed.defaultBlockState()
                  .setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                  .setValue(BlockStateProperties.BED_PART, part);
    }
}

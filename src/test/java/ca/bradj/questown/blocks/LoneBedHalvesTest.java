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

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/** Which bed blocks are lone halves, and where feet are. */
class LoneBedHalvesTest {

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

        Assertions.assertEquals(
                c.lone,
                LoneBedHalves.isLoneHalf(c.checked, world)
        );
    }

    private record FootCase(
            String why,
            BlockState half,
            BlockPos at,
            BlockPos expectedFoot
    ) {
        @Override
        public String toString() {
            return why;
        }
    }

    static Stream<Arguments> footCases() {
        BlockPos at = new BlockPos(5, 64, 5);
        return Stream.of(
                new FootCase("a foot is already its own foot",
                        half(Blocks.RED_BED, Direction.SOUTH, BedPart.FOOT),
                        at, at),
                new FootCase("a south-facing head's foot is one block north",
                        half(Blocks.RED_BED, Direction.SOUTH, BedPart.HEAD),
                        at, new BlockPos(5, 64, 4)),
                new FootCase("an east-facing head's foot is one block west",
                        half(Blocks.RED_BED, Direction.EAST, BedPart.HEAD),
                        at, new BlockPos(4, 64, 5))
        ).map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("footCases")
    void footPos_namesTheFootPlaceBedRebuildsFrom(FootCase c) {
        Assertions.assertEquals(
                c.expectedFoot,
                LoneBedHalves.footPos(c.at, c.half)
        );
    }

    private record RemovalCase(
            String why,
            BlockState atFoot,
            BlockState atHead,
            Collection<BlockPos> candidates,
            boolean setToAirSucceeds,
            List<BlockPos> expectedRemoved,
            int expectedWarnings
    ) {
        @Override
        public String toString() {
            return why;
        }
    }

    static Stream<Arguments> removalCases() {
        BlockState foot = half(Blocks.RED_BED, Direction.EAST, BedPart.FOOT);
        BlockState head = half(Blocks.RED_BED, Direction.EAST, BedPart.HEAD);
        BlockState air = Blocks.AIR.defaultBlockState();
        return Stream.of(
                new RemovalCase("no candidates means nothing to remove",
                        foot, air, List.of(), true, List.of(), 0),
                new RemovalCase("a whole bed is left in place",
                        foot, head, List.of(FOOT, HEAD), true, List.of(), 0),
                new RemovalCase("only the lone half is removed",
                        foot, air, List.of(FOOT, HEAD), true, List.of(FOOT), 1),
                new RemovalCase(
                        "a lone half whose setToAir is refused stays put",
                        foot, air, List.of(FOOT, HEAD), false, List.of(), 1)
        ).map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("removalCases")
    void removeAll_removesOnlyLoneHalvesAndSaysWhetherItDid(
            RemovalCase c
    ) {
        List<BlockPos> removed = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        boolean removedAny = LoneBedHalves.removeAll(
                c.candidates,
                world(c.atFoot, c.atHead),
                pos -> c.setToAirSucceeds && removed.add(pos),
                warnings::add
        );

        Assertions.assertEquals(c.expectedRemoved, removed);
        Assertions.assertEquals(!c.expectedRemoved.isEmpty(), removedAny);
        Assertions.assertEquals(c.expectedWarnings, warnings.size());
    }

    @Test
    void removeAll_warnsWithTheCommandThatPlacesAWholeBed() {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState head = half(Blocks.RED_BED, Direction.EAST, BedPart.HEAD);
        List<String> warnings = new ArrayList<>();

        LoneBedHalves.removeAll(
                List.of(HEAD), world(air, head), pos -> true, warnings::add
        );

        Assertions.assertEquals(
                List.of("[whole-beds] removed a lone bed head at 1 64 0 "
                        + "(rooms count only whole beds); "
                        + "use /_qtdev place_bed 0 64 0 east "
                        + "to place a whole bed"),
                warnings
        );
    }

    @Test
    void removeAll_warnsWhenTheLevelRefusesToClearALoneHalf() {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState head = half(Blocks.RED_BED, Direction.EAST, BedPart.HEAD);
        List<String> warnings = new ArrayList<>();

        LoneBedHalves.removeAll(
                List.of(HEAD), world(air, head), pos -> false, warnings::add
        );

        Assertions.assertEquals(
                List.of("[whole-beds] could not remove a lone bed head "
                        + "at 1 64 0"),
                warnings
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

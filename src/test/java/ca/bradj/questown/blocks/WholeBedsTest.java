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

/** Which bed blocks WholeBeds treats as lone halves, and where feet are. */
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
                WholeBeds.footPos(c.at, c.half)
        );
    }

    private record RemovalCase(
            String why,
            BlockState atFoot,
            BlockState atHead,
            Collection<BlockPos> candidates,
            boolean levelAcceptsAir,
            List<BlockPos> expectedRemoved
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
                        foot, air, List.of(), true, List.of()),
                new RemovalCase("a whole bed is left in place",
                        foot, head, List.of(FOOT, HEAD), true, List.of()),
                new RemovalCase("only the lone half is removed",
                        foot, air, List.of(FOOT, HEAD), true, List.of(FOOT)),
                new RemovalCase("a lone half the level keeps is not removed",
                        foot, air, List.of(FOOT, HEAD), false, List.of())
        ).map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("removalCases")
    void removeLoneHalves_removesOnlyLoneHalvesAndSaysWhetherItDid(
            RemovalCase c
    ) {
        List<BlockPos> removed = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        boolean removedAny = WholeBeds.removeLoneHalves(
                c.candidates,
                world(c.atFoot, c.atHead),
                pos -> c.levelAcceptsAir && removed.add(pos),
                warnings::add
        );

        Assertions.assertEquals(c.expectedRemoved, removed);
        Assertions.assertEquals(!c.expectedRemoved.isEmpty(), removedAny);
        Assertions.assertEquals(c.expectedRemoved.size(), warnings.size());
    }

    @Test
    void removeLoneHalves_warnsWithTheCommandThatPlacesAWholeBed() {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState head = half(Blocks.RED_BED, Direction.EAST, BedPart.HEAD);
        List<String> warnings = new ArrayList<>();

        WholeBeds.removeLoneHalves(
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

    private record PlaceCase(
            String why,
            boolean footAccepted,
            boolean headAccepted,
            List<BlockPos> expectedAsked,
            boolean expectedPlaced
    ) {
        @Override
        public String toString() {
            return why;
        }
    }

    static Stream<Arguments> placeCases() {
        return Stream.of(
                new PlaceCase("both halves set is a placed bed",
                        true, true, List.of(FOOT, HEAD), true),
                new PlaceCase("a rejected head is not a placed bed",
                        true, false, List.of(FOOT, HEAD), false),
                new PlaceCase("a rejected foot leaves the head unset",
                        false, true, List.of(FOOT), false)
        ).map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("placeCases")
    void place_saysWhetherBothHalvesWereSet(PlaceCase c) {
        List<BlockPos> asked = new ArrayList<>();

        boolean placed = WholeBeds.place(FOOT, Direction.EAST, (pos, s) -> {
            asked.add(pos);
            return pos.equals(FOOT) ? c.footAccepted : c.headAccepted;
        });

        Assertions.assertEquals(c.expectedPlaced, placed);
        Assertions.assertEquals(c.expectedAsked, asked);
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

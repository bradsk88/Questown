package ca.bradj.questown.town.recreation;

import ca.bradj.questown.blocks.SeatingMarkerBlock;
import ca.bradj.roomrecipes.adapter.RoomRecipeMatch;
import ca.bradj.roomrecipes.core.space.InclusiveSpace;
import ca.bradj.roomrecipes.core.space.Position;
import ca.bradj.roomrecipes.serialization.MCRoom;
import com.google.common.collect.ImmutableList;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

class RecreationSiteScannerTest {

    private static final BlockPos SPOT = new BlockPos(2, 64, 2);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** Air everywhere but the blocks put in it. */
    private static final class FakeLevel implements BlockGetter {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();

        FakeLevel with(BlockPos pos, BlockState state) {
            blocks.put(pos, state);
            return this;
        }

        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinBuildHeight() {
            return -64;
        }
    }

    /**
     * A mod block can't be built once the registries are frozen, so the
     * marker's state is a stand-in that answers as a placed marker does.
     */
    private static BlockState marker(Direction facing) {
        BlockState state = Mockito.mock(BlockState.class);
        Mockito.when(state.getBlock())
                .thenReturn(Mockito.mock(SeatingMarkerBlock.class));
        Mockito.when(state.getValue(SeatingMarkerBlock.FACING))
                .thenReturn(facing);
        return state;
    }

    private static BlockState stone() {
        return Blocks.STONE.defaultBlockState();
    }

    static Stream<Arguments> standable() {
        return Stream.of(
                Arguments.of(
                        "open air over stone",
                        new FakeLevel().with(SPOT.below(), stone()),
                        true
                ),
                Arguments.of(
                        "carpet over stone is floor",
                        new FakeLevel()
                                .with(SPOT.below(), stone())
                                .with(SPOT, Blocks.WHITE_CARPET
                                        .defaultBlockState()),
                        true
                ),
                Arguments.of(
                        "a slab is furniture, not floor",
                        new FakeLevel()
                                .with(SPOT.below(), stone())
                                .with(SPOT, Blocks.OAK_SLAB
                                        .defaultBlockState()),
                        false
                ),
                Arguments.of(
                        "something solid where the head goes",
                        new FakeLevel()
                                .with(SPOT.below(), stone())
                                .with(SPOT.above(), stone()),
                        false
                ),
                Arguments.of(
                        "no floor below",
                        new FakeLevel(),
                        false
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("standable")
    void isStandable(String reason, FakeLevel level, boolean want) {
        Assertions.assertEquals(
                want, RecreationSiteScanner.isStandable(level, SPOT), reason
        );
    }

    private static final BlockPos OUTSIDE = new BlockPos(10, 64, 10);

    /** A room whose floor holds {@link #SPOT} but not {@link #OUTSIDE}. */
    private static List<RoomRecipeMatch<MCRoom>> roomAroundSpot() {
        MCRoom room = new MCRoom(
                new Position(0, 0),
                ImmutableList.of(InclusiveSpace.from(0, 0).to(3, 3)),
                64
        );
        return List.of(new RoomRecipeMatch<>(
                room,
                ImmutableList.of(new ResourceLocation("questown", "room")),
                ImmutableList.of()
        ));
    }

    @Test
    void anUnplacedMarkerInsideARoom_isASeat_andOneOutsideIsNot() {
        FakeLevel level = new FakeLevel()
                .with(SPOT, marker(Direction.EAST))
                .with(OUTSIDE, marker(Direction.NORTH));

        RecreationSites sites = RecreationSiteScanner.scan(
                level, roomAroundSpot(), List.of()
        );

        Assertions.assertEquals(
                List.of(new Seat(SPOT, Direction.EAST)), sites.restSeats()
        );
    }

    @Test
    void aPlacedMarkerOutsideEveryRoom_isASeat() {
        FakeLevel level = new FakeLevel()
                .with(OUTSIDE, marker(Direction.NORTH));

        RecreationSites sites = RecreationSiteScanner.scan(
                level, List.of(), List.of(OUTSIDE)
        );

        Assertions.assertEquals(
                List.of(new Seat(OUTSIDE, Direction.NORTH)),
                sites.restSeats()
        );
    }

    @Test
    void aPlacedMarkerInsideARoom_countsOnce() {
        FakeLevel level = new FakeLevel().with(SPOT, marker(Direction.EAST));

        RecreationSites sites = RecreationSiteScanner.scan(
                level, roomAroundSpot(), List.of(SPOT)
        );

        Assertions.assertEquals(
                List.of(new Seat(SPOT, Direction.EAST)), sites.restSeats()
        );
    }

    @Test
    void aPlacedPositionWithNoMarkerLeft_isNotASeat() {
        RecreationSites sites = RecreationSiteScanner.scan(
                new FakeLevel(), List.of(), List.of(OUTSIDE)
        );

        Assertions.assertEquals(List.of(), sites.restSeats());
    }

    @Test
    void isSeat_onlyForAMarker() {
        FakeLevel level = new FakeLevel().with(SPOT, marker(Direction.EAST));
        Assertions.assertTrue(RecreationSiteScanner.isSeat(level, SPOT));
        Assertions.assertFalse(
                RecreationSiteScanner.isSeat(level, SPOT.above())
        );
    }
}

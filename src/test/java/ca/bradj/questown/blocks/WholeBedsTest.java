package ca.bradj.questown.blocks;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

class WholeBedsTest {

    private static final BlockPos FOOT = new BlockPos(0, 64, 0);
    private static final BlockPos HEAD = FOOT.relative(Direction.EAST);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private record PlaceCase(
            String why,
            boolean footAccepted,
            boolean headAccepted,
            List<BlockPos> expectedAsked,
            Optional<BedPart> expectedRefused
    ) {
        @Override
        public String toString() {
            return why;
        }
    }

    static Stream<Arguments> placeCases() {
        return Stream.of(
                new PlaceCase("both halves set leaves nothing refused",
                        true, true, List.of(FOOT, HEAD), Optional.empty()),
                new PlaceCase("a refused head is named as refused",
                        true, false, List.of(FOOT, HEAD),
                        Optional.of(BedPart.HEAD)),
                new PlaceCase("a refused foot is named and the head is skipped",
                        false, true, List.of(FOOT),
                        Optional.of(BedPart.FOOT))
        ).map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("placeCases")
    void place_namesTheFirstRefusedHalf(PlaceCase c) {
        List<BlockPos> asked = new ArrayList<>();

        Optional<BedPart> refused = WholeBeds.place(
                FOOT, Direction.EAST, (pos, state) -> {
                    asked.add(pos);
                    return pos.equals(FOOT) ? c.footAccepted : c.headAccepted;
                }
        );

        Assertions.assertEquals(c.expectedRefused, refused);
        Assertions.assertEquals(c.expectedAsked, asked);
    }
}

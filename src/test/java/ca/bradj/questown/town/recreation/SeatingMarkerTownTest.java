package ca.bradj.questown.town.recreation;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

class SeatingMarkerTownTest {

    private static final BlockPos MARKER = new BlockPos(0, 64, 0);
    private static final int RADIUS = 10;

    static Stream<Arguments> nearestFlags() {
        BlockPos near = new BlockPos(3, 64, 0);
        BlockPos far = new BlockPos(8, 64, 0);
        BlockPos atRadius = new BlockPos(RADIUS, 64, 0);
        BlockPos pastRadius = new BlockPos(RADIUS + 1, 64, 0);
        BlockPos highAbove = new BlockPos(3, 200, 0);
        return Stream.of(
                Arguments.of(
                        "the nearer flag wins, because the marker joins "
                                + "the town it sits closest to",
                        List.of(far, near),
                        Optional.of(near)
                ),
                Arguments.of(
                        "a flag exactly at the radius counts, because the "
                                + "radius is inclusive",
                        List.of(atRadius), // distance == RADIUS
                        Optional.of(atRadius)
                ),
                Arguments.of(
                        "a flag past the radius is ignored, because the "
                                + "marker is outside that town",
                        List.of(pastRadius), // distance == RADIUS + 1
                        Optional.empty()
                ),
                Arguments.of(
                        "a flag far above still counts, because only "
                                + "horizontal distance is measured",
                        List.of(highAbove), // same x/z as near, y 200
                        Optional.of(highAbove)
                ),
                Arguments.of(
                        "no flags gives no town, because there is none "
                                + "to join",
                        List.of(),
                        Optional.empty()
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nearestFlags")
    void nearestWithin(
            String reason,
            List<BlockPos> flags,
            Optional<BlockPos> want
    ) {
        Optional<BlockPos> got = SeatingMarkerTown.nearestWithin(
                flags, Function.identity(), MARKER, RADIUS
        );

        Assertions.assertEquals(want, got, reason);
    }
}

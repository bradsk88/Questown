package ca.bradj.questown.town.recreation;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

class SeatedGazeTest {

    private static final Vec3 EYE = new Vec3(0.5, 65, 0.5);
    // Yaw 270 faces east (+x), as a marker facing east seats its sitter.
    private static final float EAST = 270;

    private static void assertYaw(float want, float got) {
        Assertions.assertEquals(0, Mth.wrapDegrees(got - want), 0.01);
    }

    static Stream<Arguments> looksAtNoOne() {
        return Stream.of(
                Arguments.of("nobody near", List.of()),
                Arguments.of(
                        "someone behind",
                        List.of(new Vec3(-3.5, 65, 0.5))
                ),
                Arguments.of(
                        "someone too far",
                        List.of(new Vec3(10.5, 65, 0.5))
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("looksAtNoOne")
    void looksAtNoOne(String reason, List<Vec3> others) {
        Assertions.assertEquals(
                Optional.empty(), SeatedGaze.pick(EYE, EAST, others), reason
        );
    }

    @Test
    void someoneInFront_isLookedAt() {
        Vec3 passer = new Vec3(4.5, 65, 2.5);
        Assertions.assertEquals(
                Optional.of(passer),
                SeatedGaze.pick(EYE, EAST, List.of(passer))
        );
    }

    @Test
    void theNearestInFront_wins() {
        Vec3 near = new Vec3(2.5, 65, 1.5);
        Vec3 farther = new Vec3(5.5, 65, -1.5);
        Assertions.assertEquals(
                Optional.of(near),
                SeatedGaze.pick(EYE, EAST, List.of(farther, near))
        );
    }

    @Test
    void yawTo_matchesTheMarkerFacings() {
        assertYaw(270, SeatedGaze.yawTo(EYE, EYE.add(1, 0, 0)));
        assertYaw(0, SeatedGaze.yawTo(EYE, EYE.add(0, 0, 1)));
        assertYaw(90, SeatedGaze.yawTo(EYE, EYE.add(-1, 0, 0)));
    }

    @ParameterizedTest(name = "{3}")
    @CsvSource({
            "0, 0.5, 4.5, yaw 0 faces south",
            "90, -3.5, 0.5, yaw 90 faces west",
            "180, 0.5, -3.5, yaw 180 faces north",
            "270, 4.5, 0.5, yaw 270 faces east",
    })
    void pointAlong_liesOnTheYaw(
            float yaw,
            double wantX,
            double wantZ,
            String reason
    ) {
        Vec3 p = SeatedGaze.pointAlong(EYE, yaw);
        Assertions.assertEquals(wantX, p.x, 1e-6, reason);
        Assertions.assertEquals(EYE.y, p.y, 1e-6, reason);
        Assertions.assertEquals(wantZ, p.z, 1e-6, reason);
    }

    @Test
    void idleGlance_spansBothSides() {
        Assertions.assertEquals(
                -SeatedGaze.IDLE_SPREAD, SeatedGaze.idleGlance(0)
        );
        Assertions.assertEquals(
                SeatedGaze.IDLE_SPREAD,
                SeatedGaze.idleGlance(2 * SeatedGaze.IDLE_SPREAD)
        );
    }
}

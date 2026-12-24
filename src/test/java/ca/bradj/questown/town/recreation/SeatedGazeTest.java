package ca.bradj.questown.town.recreation;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class SeatedGazeTest {

    private static final Vec3 EYE = new Vec3(0.5, 65, 0.5);
    // Yaw 270 faces east (+x), as a marker facing east seats its sitter.
    private static final float EAST = 270;

    @Test
    void nobodyNear_looksAtNoOne() {
        Assertions.assertNull(SeatedGaze.pick(EYE, EAST, List.of()));
    }

    @Test
    void someoneInFront_isLookedAt() {
        Vec3 passer = new Vec3(4.5, 65, 2.5);
        Assertions.assertEquals(passer, SeatedGaze.pick(EYE, EAST, List.of(passer)));
    }

    @Test
    void someoneBehind_isNotLookedAt() {
        Vec3 behind = new Vec3(-3.5, 65, 0.5);
        Assertions.assertNull(SeatedGaze.pick(EYE, EAST, List.of(behind)));
    }

    @Test
    void someoneTooFar_isNotLookedAt() {
        Vec3 far = new Vec3(10.5, 65, 0.5);
        Assertions.assertNull(SeatedGaze.pick(EYE, EAST, List.of(far)));
    }

    @Test
    void theNearestInFront_wins() {
        Vec3 near = new Vec3(2.5, 65, 1.5);
        Vec3 farther = new Vec3(5.5, 65, -1.5);
        Assertions.assertEquals(near, SeatedGaze.pick(EYE, EAST, List.of(farther, near)));
    }

    @Test
    void yawTo_matchesTheMarkerFacings() {
        Assertions.assertEquals(0, Mth.wrapDegrees(SeatedGaze.yawTo(EYE, EYE.add(1, 0, 0)) - 270), 0.01);
        Assertions.assertEquals(0, Mth.wrapDegrees(SeatedGaze.yawTo(EYE, EYE.add(0, 0, 1)) - 0), 0.01);
        Assertions.assertEquals(0, Mth.wrapDegrees(SeatedGaze.yawTo(EYE, EYE.add(-1, 0, 0)) - 90), 0.01);
    }

    @Test
    void pointAlong_liesOnTheYaw() {
        Vec3 p = SeatedGaze.pointAlong(EYE, EAST);
        Assertions.assertEquals(4.5, p.x, 1e-6);
        Assertions.assertEquals(0.5, p.z, 1e-6);
    }

    @Test
    void idleGlance_spansBothSides() {
        Assertions.assertEquals(-SeatedGaze.IDLE_SPREAD, SeatedGaze.idleGlance(0));
        Assertions.assertEquals(SeatedGaze.IDLE_SPREAD, SeatedGaze.idleGlance(2 * SeatedGaze.IDLE_SPREAD));
    }
}

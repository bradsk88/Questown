package ca.bradj.questown.town.recreation;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Where a seated villager looks: the nearest villager or player in front of
 * it, else a glance to one side. Only the head turns; the body keeps facing
 * the seat.
 */
public final class SeatedGaze {

    private SeatedGaze() {
    }

    public static final double RADIUS = 8;
    /**
     * How far the head turns from the body, as vanilla's
     * {@code maxHeadYRot}.
     */
    static final float MAX_TURN = 75;
    /**
     * An idle glance is up to this many degrees either side of the seat's
     * facing.
     */
    public static final int IDLE_SPREAD = 60;

    /**
     * @param others the eyes of the villagers and players nearby, not this
     *               one's
     * @return the nearest of {@code others} within {@link #RADIUS} that the
     * head can turn to, or null
     */
    public static @Nullable Vec3 pick(
            Vec3 eye,
            float bodyYaw,
            List<Vec3> others
    ) {
        Vec3 best = null;
        double bestDist = RADIUS * RADIUS;
        for (Vec3 o : others) {
            double d = o.distanceToSqr(eye);
            if (d > bestDist) {
                continue;
            }
            float turn = Mth.wrapDegrees(yawTo(eye, o) - bodyYaw);
            if (Math.abs(turn) > MAX_TURN) {
                continue;
            }
            best = o;
            bestDist = d;
        }
        return best;
    }

    /**
     * The yaw that faces {@code to} from {@code from}, as
     * {@link net.minecraft.world.entity.ai.control.LookControl} turns.
     */
    static float yawTo(Vec3 from, Vec3 to) {
        double radians = Mth.atan2(to.z - from.z, to.x - from.x);
        return (float) (radians * (180F / Math.PI)) - 90.0F;
    }

    /** A point at eye height a few blocks out along {@code yaw}. */
    public static Vec3 pointAlong(Vec3 eye, float yaw) {
        double r = Math.toRadians(yaw);
        return eye.add(-Math.sin(r) * 4, 0, Math.cos(r) * 4);
    }

    /** @param roll a random int in [0, 2 * {@link #IDLE_SPREAD}] */
    public static float idleGlance(int roll) {
        return roll - IDLE_SPREAD;
    }
}

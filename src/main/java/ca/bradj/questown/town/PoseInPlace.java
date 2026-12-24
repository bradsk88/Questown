package ca.bradj.questown.town;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Pose;

/**
 * A pose a job asks of a villager at a block. A seated pose also gives where the villager's feet go
 * ({@code feetY}), the way it faces ({@code yRot}) and where it stands when it gets up ({@code exit}).
 * 1.19.2 has no sitting {@link Pose}, so a seated villager stands and {@code seated} says it sits.
 */
public record PoseInPlace(
        Pose pose,
        BlockPos place,
        double feetY,
        float yRot,
        BlockPos exit,
        boolean seated
) {
    public PoseInPlace(Pose pose, BlockPos place) {
        this(pose, place, place.getY(), 0, place, false);
    }

    public static PoseInPlace seated(BlockPos place, double feetY, float yRot, BlockPos exit) {
        return new PoseInPlace(Pose.STANDING, place, feetY, yRot, exit, true);
    }
}

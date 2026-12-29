package ca.bradj.questown.town;

import net.minecraft.core.BlockPos;

/**
 * Sitting on the seat at {@code place}: the villager's feet at
 * {@code feetY}, facing {@code yRot}, and standing at {@code exit} when it
 * gets up. 1.19.2 has no sitting {@link net.minecraft.world.entity.Pose},
 * so a seated villager stands and a synced flag draws it seated.
 */
public record SeatedPose(
        BlockPos place,
        double feetY,
        float yRot,
        BlockPos exit
) implements RequestedPose {
}

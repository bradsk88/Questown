package ca.bradj.questown.town.recreation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * A block a villager can sit on: where, how high the seat surface is above the block's base, the way a
 * sitter faces, and the floor cell it walks to before sitting.
 */
public record Seat(BlockPos pos, Height height, Direction facing, BlockPos approach) {

    public Seat(BlockPos pos, Height height, Direction facing) {
        this(pos, height, facing, pos);
    }

    public enum Height {
        /** A seating marker: one pixel thick, so the sitter is on the floor. */
        MARKER(1.0 / 16.0);

        public final double surface;

        Height(double surface) {
            this.surface = surface;
        }
    }

    /** How far below the seat surface a seated villager's feet are: the sitting model's hips sit on the surface. */
    public static final double SITTER_FEET_BELOW_SURFACE = 0.55;

    public double sitterFeetY() {
        return pos.getY() + height.surface - SITTER_FEET_BELOW_SURFACE;
    }
}

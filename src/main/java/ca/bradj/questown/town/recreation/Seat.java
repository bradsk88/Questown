package ca.bradj.questown.town.recreation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

/**
 * A seating marker a villager can sit on, and the way a sitter faces. The
 * villager walks onto the marker itself before sitting.
 */
public record Seat(BlockPos pos, Direction facing) {

    /** A seating marker is one pixel thick, so the sitter is on the floor. */
    private static final double SURFACE = 1.0 / 16.0;

    /**
     * How far below the seat surface a seated villager's feet are: the
     * sitting model's hips sit on the surface.
     */
    private static final double SITTER_FEET_BELOW_SURFACE = 0.55;

    double sitterFeetY() {
        return pos.getY() + SURFACE - SITTER_FEET_BELOW_SURFACE;
    }

    /** As {@link #parse} reads it. */
    public String serialize() {
        return pos.asLong() + "," + facing.getName();
    }

    /**
     * Reads {@link #serialize}'s form. Older saves held a height and an
     * approach cell too: the first field after the position that names a
     * direction is the facing, and the rest are ignored.
     */
    public static Optional<Seat> parse(@Nullable String s) {
        if (s == null || s.isEmpty()) {
            return Optional.empty();
        }
        String[] parts = s.split(",");
        BlockPos pos = BlockPos.of(Long.parseLong(parts[0]));
        return Arrays.stream(parts)
                .skip(1)
                .map(Direction::byName)
                .filter(Objects::nonNull)
                .findFirst()
                .map(facing -> new Seat(pos, facing));
    }
}

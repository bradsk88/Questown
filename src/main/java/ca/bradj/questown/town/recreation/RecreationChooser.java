package ca.bradj.questown.town.recreation;

import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntUnaryOperator;

/**
 * Picks what a villager on downtime does next: sit on a free seat, or
 * wander as {@link ca.bradj.questown.integration.RandomShortLivedWorkSpot}
 * does.
 */
public final class RecreationChooser {

    private RecreationChooser() {
    }

    /**
     * With a free seat, a villager sits 3 times in 5: the seats get used,
     * and the town still has villagers walking about between them.
     */
    static final int SIT_WEIGHT = 3;
    static final int WANDER_WEIGHT = 2;

    /**
     * @param claimedSeats seats other villagers sit on or are walking to
     * @param random       a random int in [0, bound)
     * @return the seat to sit on, or empty to wander
     */
    public static Optional<Seat> choose(
            RecreationSites sites,
            Set<BlockPos> claimedSeats,
            IntUnaryOperator random
    ) {
        List<Seat> free = sites.restSeats().stream()
                .filter(s -> !claimedSeats.contains(s.pos()))
                .toList();
        if (free.isEmpty()) {
            return Optional.empty();
        }
        int roll = random.applyAsInt(SIT_WEIGHT + WANDER_WEIGHT);
        if (roll >= SIT_WEIGHT) {
            return Optional.empty();
        }
        return Optional.of(free.get(random.applyAsInt(free.size())));
    }
}

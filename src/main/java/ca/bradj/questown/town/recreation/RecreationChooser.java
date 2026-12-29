package ca.bradj.questown.town.recreation;

import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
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

    public enum Activity {
        SIT, WANDER
    }

    /** Where to go and how to sit. */
    public record Plan(Activity activity, BlockPos target, @Nullable Seat seat) {
    }

    /** Sitting is a little likelier than wandering, when there is a free seat. */
    static final ImmutableMap<Activity, Integer> WEIGHTS = ImmutableMap.of(
            Activity.SIT, 3, Activity.WANDER, 2
    );

    /**
     * @param claimedSeats seats other villagers sit on or are walking to
     * @param random       a random int in [0, bound)
     * @return empty for the town's ordinary wander
     */
    public static Optional<Plan> choose(
            RecreationSites sites,
            Set<BlockPos> claimedSeats,
            IntUnaryOperator random
    ) {
        List<Seat> free = free(sites.restSeats(), claimedSeats);
        if (free.isEmpty()) {
            return Optional.empty();
        }
        int sit = WEIGHTS.get(Activity.SIT);
        int roll = random.applyAsInt(sit + WEIGHTS.get(Activity.WANDER));
        if (roll >= sit) {
            return Optional.empty();
        }
        Seat seat = free.get(random.applyAsInt(free.size()));
        return Optional.of(new Plan(Activity.SIT, seat.approach(), seat));
    }

    private static List<Seat> free(List<Seat> seats, Set<BlockPos> claimed) {
        List<Seat> out = new ArrayList<>();
        for (Seat s : seats) {
            if (!claimed.contains(s.pos())) {
                out.add(s);
            }
        }
        return out;
    }
}

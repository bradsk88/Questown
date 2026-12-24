package ca.bradj.questown.town.recreation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntUnaryOperator;

class RecreationChooserTest {

    private static final Seat A = new Seat(new BlockPos(10, 64, 10), Seat.Height.MARKER, Direction.NORTH);
    private static final Seat B = new Seat(new BlockPos(12, 64, 10), Seat.Height.MARKER, Direction.EAST);

    /** Returns the given rolls in order, each checked against its bound. */
    private static IntUnaryOperator rolls(int... values) {
        Deque<Integer> q = new ArrayDeque<>();
        for (int v : values) {
            q.add(v);
        }
        return bound -> {
            int v = q.remove();
            Assertions.assertTrue(v < bound, "roll " + v + " out of bound " + bound);
            return v;
        };
    }

    @Test
    void noSeats_wanders() {
        Assertions.assertEquals(Optional.empty(), RecreationChooser.choose(RecreationSites.NONE, Set.of(), rolls()));
    }

    @Test
    void everySeatClaimed_wanders() {
        RecreationSites sites = new RecreationSites(List.of(A, B));
        Assertions.assertEquals(
                Optional.empty(),
                RecreationChooser.choose(sites, Set.of(A.pos(), B.pos()), rolls())
        );
    }

    @Test
    void rollInTheSitShare_sitsOnAFreeSeat() {
        RecreationSites sites = new RecreationSites(List.of(A));
        RecreationChooser.Plan plan = RecreationChooser.choose(sites, Set.of(), rolls(2, 0)).orElseThrow();
        Assertions.assertEquals(RecreationChooser.Activity.SIT, plan.activity());
        Assertions.assertEquals(A, plan.seat());
        Assertions.assertEquals(A.approach(), plan.target());
    }

    @Test
    void rollInTheWanderShare_wanders() {
        RecreationSites sites = new RecreationSites(List.of(A));
        Assertions.assertEquals(Optional.empty(), RecreationChooser.choose(sites, Set.of(), rolls(3)));
    }

    @Test
    void sitIsThreeInFive() {
        Assertions.assertEquals(3, RecreationChooser.WEIGHTS.get(RecreationChooser.Activity.SIT));
        Assertions.assertEquals(2, RecreationChooser.WEIGHTS.get(RecreationChooser.Activity.WANDER));
    }

    @Test
    void aClaimedSeat_isSkipped() {
        RecreationSites sites = new RecreationSites(List.of(A, B));
        RecreationChooser.Plan plan = RecreationChooser.choose(sites, Set.of(A.pos()), rolls(0, 0)).orElseThrow();
        Assertions.assertEquals(B, plan.seat());
    }
}

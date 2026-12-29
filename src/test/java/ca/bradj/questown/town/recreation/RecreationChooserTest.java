package ca.bradj.questown.town.recreation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.stream.Stream;

class RecreationChooserTest {

    private static final Seat A = new Seat(
            new BlockPos(10, 64, 10), Seat.Height.MARKER, Direction.NORTH
    );
    private static final Seat B = new Seat(
            new BlockPos(12, 64, 10), Seat.Height.MARKER, Direction.EAST
    );

    /** Returns the given rolls in order, each checked against its bound. */
    private static IntUnaryOperator rolls(int... values) {
        Deque<Integer> q = new ArrayDeque<>();
        for (int v : values) {
            q.add(v);
        }
        return bound -> {
            int v = q.remove();
            Assertions.assertTrue(
                    v < bound, "roll " + v + " out of bound " + bound
            );
            return v;
        };
    }

    static Stream<Arguments> wanders() {
        return Stream.of(
                Arguments.of(
                        "no seats", List.of(), Set.of(), new int[]{}
                ),
                Arguments.of(
                        "every seat claimed",
                        List.of(A, B),
                        Set.of(A.pos(), B.pos()),
                        new int[]{}
                ),
                Arguments.of(
                        "the roll lands in the wander share",
                        List.of(A),
                        Set.of(),
                        new int[]{3}
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("wanders")
    void wanders(
            String reason,
            List<Seat> seats,
            Set<BlockPos> claimed,
            int[] rolls
    ) {
        RecreationSites sites = new RecreationSites(seats);
        Assertions.assertEquals(
                Optional.empty(),
                RecreationChooser.choose(sites, claimed, rolls(rolls)),
                reason
        );
    }

    @Test
    void rollInTheSitShare_sitsOnAFreeSeat() {
        RecreationSites sites = new RecreationSites(List.of(A));
        RecreationChooser.Plan plan = RecreationChooser.choose(
                sites, Set.of(), rolls(2, 0)
        ).orElseThrow();
        Assertions.assertEquals(RecreationChooser.Activity.SIT, plan.activity());
        Assertions.assertEquals(A, plan.seat());
        Assertions.assertEquals(A.approach(), plan.target());
    }

    @Test
    void aClaimedSeat_isSkipped() {
        RecreationSites sites = new RecreationSites(List.of(A, B));
        RecreationChooser.Plan plan = RecreationChooser.choose(
                sites, Set.of(A.pos()), rolls(0, 0)
        ).orElseThrow();
        Assertions.assertEquals(B, plan.seat());
    }
}

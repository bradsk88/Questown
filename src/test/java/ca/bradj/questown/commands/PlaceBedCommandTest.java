package ca.bradj.questown.commands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** What place_bed tells the player who ran it. */
class PlaceBedCommandTest {

    private static final BlockPos FOOT = new BlockPos(10, 64, -20);
    private static final BlockPos HEAD = FOOT.relative(Direction.EAST);

    private record Case(
            String why,
            Set<BlockPos> unloaded,
            Set<BlockPos> outsideBorder,
            Optional<String> expectedFailure
    ) {
        @Override
        public String toString() {
            return why;
        }
    }

    static Stream<Arguments> cases() {
        return Stream.of(
                new Case("both halves loaded and inside the border",
                        Set.of(), Set.of(), Optional.empty()),
                new Case("a head in an unloaded chunk fails",
                        Set.of(HEAD), Set.of(),
                        Optional.of("Can't place a bed: its head at "
                                + "11 64 -20 is not loaded")),
                new Case("a head beyond the world border fails",
                        Set.of(), Set.of(HEAD),
                        Optional.of("Can't place a bed: its head at "
                                + "11 64 -20 is outside the world border")),
                new Case("a foot beyond the world border fails",
                        Set.of(), Set.of(FOOT, HEAD),
                        Optional.of("Can't place a bed: its foot at "
                                + "10 64 -20 is outside the world border"))
        ).map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void whyBedCannotGoAt(Case c) {
        Predicate<BlockPos> isLoaded = pos -> !c.unloaded.contains(pos);
        Predicate<BlockPos> isInsideBorder =
                pos -> !c.outsideBorder.contains(pos);

        Optional<String> failure = PlaceBedCommand.whyBedCannotGoAt(
                FOOT, Direction.EAST, isLoaded, isInsideBorder
        ).map(Component::getString);

        Assertions.assertEquals(c.expectedFailure, failure);
    }

    @Test
    void placedMessage_namesTheFoot() {
        Assertions.assertEquals(
                "Placed a bed at 10 64 -20",
                PlaceBedCommand.placedMessage(FOOT).getString()
        );
    }

    @Test
    void notPlacedMessage_namesTheFoot() {
        Assertions.assertEquals(
                "Could not place a bed at 10 64 -20",
                PlaceBedCommand.notPlacedMessage(FOOT).getString()
        );
    }
}

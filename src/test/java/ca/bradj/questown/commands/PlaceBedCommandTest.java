package ca.bradj.questown.commands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

class PlaceBedCommandTest {

    private static final BlockPos FOOT = new BlockPos(10, 64, -20);
    private static final BlockPos HEAD = FOOT.relative(Direction.EAST);

    private record SpotCase(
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

    static Stream<Arguments> spotCases() {
        return Stream.of(
                new SpotCase("a loaded spot inside the border gives no failure",
                        Set.of(), Set.of(), Optional.empty()),
                new SpotCase("a head in an unloaded chunk is named",
                        Set.of(HEAD), Set.of(),
                        Optional.of("Can't place a bed: its head at "
                                + "11 64 -20 is not loaded")),
                new SpotCase("a head beyond the world border is named",
                        Set.of(), Set.of(HEAD),
                        Optional.of("Can't place a bed: its head at "
                                + "11 64 -20 is outside the world border")),
                new SpotCase("with both halves past the border, "
                        + "the foot is named first",
                        Set.of(), Set.of(FOOT, HEAD),
                        Optional.of("Can't place a bed: its foot at "
                                + "10 64 -20 is outside the world border"))
        ).map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spotCases")
    void whyBedCannotGoAt_namesTheFirstHalfThatCannotHoldABed(SpotCase c) {
        Predicate<BlockPos> isLoaded = pos -> !c.unloaded.contains(pos);
        Predicate<BlockPos> isInsideBorder =
                pos -> !c.outsideBorder.contains(pos);

        Optional<String> failure = PlaceBedCommand.whyBedCannotGoAt(
                FOOT, Direction.EAST, isLoaded, isInsideBorder
        ).map(Component::getString);

        Assertions.assertEquals(c.expectedFailure, failure);
    }

    private record MessageCase(
            String why,
            Supplier<Component> message,
            String expected
    ) {
        @Override
        public String toString() {
            return why;
        }
    }

    static Stream<Arguments> messageCases() {
        return Stream.of(
                new MessageCase("a placed bed is named by its foot",
                        () -> PlaceBedCommand.placedMessage(FOOT),
                        "Placed a bed at 10 64 -20"),
                new MessageCase("a refused foot is named by its own spot",
                        () -> PlaceBedCommand.refusedMessage(
                                FOOT, Direction.EAST, BedPart.FOOT
                        ),
                        "Can't place a bed: its foot at 10 64 -20 "
                                + "was refused"),
                new MessageCase("a refused head is named by its own spot",
                        () -> PlaceBedCommand.refusedMessage(
                                FOOT, Direction.EAST, BedPart.HEAD
                        ),
                        "Can't place a bed: its head at 11 64 -20 "
                                + "was refused")
        ).map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("messageCases")
    void messages_nameTheSpotSoThePlayerCanFindIt(MessageCase c) {
        Assertions.assertEquals(c.expected, c.message.get().getString());
    }
}

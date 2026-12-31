package ca.bradj.questown.commands;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.function.Function;
import java.util.stream.Stream;

/** The chat line place_bed sends names vanilla's verdict and the foot. */
class PlaceBedCommandTest {

    private static final BlockPos FOOT = new BlockPos(-12, 64, 30);

    static Stream<Arguments> messages() {
        Function<BlockPos, Component> placed = PlaceBedCommand::placedMessage;
        Function<BlockPos, Component> refused =
                PlaceBedCommand::refusedMessage;
        return Stream.of(
                Arguments.of(
                        "vanilla placed it: names the foot",
                        placed, "Placed a bed at -12 64 30"
                ),
                Arguments.of(
                        "vanilla refused it: names the foot",
                        refused, "Can't place a bed at -12 64 30"
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("messages")
    void sendsTheVerdictWithTheFootPosition(
            String why,
            Function<BlockPos, Component> message,
            String expected
    ) {
        Assertions.assertEquals(expected, message.apply(FOOT).getString());
    }
}

package ca.bradj.questown.commands;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

class PlaceBedCommandTest {

    static Stream<Arguments> verdicts() {
        return Stream.of(
                Arguments.of(
                        "placed: names the foot so the bed can be found",
                        true, "Placed a bed at -12 64 30"
                ),
                Arguments.of(
                        "refused: names the foot so the spot can be checked",
                        false, "Can't place a bed at -12 64 30"
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("verdicts")
    void feedbackStatesTheVerdictAtTheFoot(
            String why,
            boolean placed,
            String expected
    ) {
        BlockPos foot = new BlockPos(-12, 64, 30);
        Assertions.assertEquals(
                expected,
                PlaceBedCommand.feedbackFor(placed, foot).getString()
        );
    }
}
